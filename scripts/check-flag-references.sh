#!/bin/bash
# ============================================================
# check-flag-references.sh
#
# Unleash에 등록된 flag 목록과 소스코드 내 참조를 비교해
# 불일치 항목을 찾는 스크립트.
#
# 출력:
#   [ORPHAN]  코드에 있지만 Unleash에 없는 flag  → 삭제된 flag가 코드에 잔존
#   [UNUSED]  Unleash에 있지만 코드에 없는 flag  → 사실상 dead flag 후보
#
# 사용법:
#   UNLEASH_URL=http://localhost:4242 \
#   UNLEASH_ADMIN_TOKEN=*:*.token \
#   SOURCE_DIR=./src \
#   bash scripts/check-flag-references.sh
# ============================================================

UNLEASH_URL="${UNLEASH_URL:-http://localhost:4242}"
UNLEASH_ADMIN_TOKEN="${UNLEASH_ADMIN_TOKEN:-*:*.unleash-insecure-admin-token}"
SOURCE_DIR="${SOURCE_DIR:-./src}"
PUSHGATEWAY_URL="${PUSHGATEWAY_URL:-http://localhost:9091}"

echo "======================================"
echo " Flag Reference Check"
echo " Unleash : $UNLEASH_URL"
echo " Source  : $SOURCE_DIR"
echo "======================================"

# ── 1. Unleash에서 flag 목록 조회 ──────────────────────────
echo ""
echo "[1/3] Unleash에서 flag 목록 조회 중..."

RESPONSE=$(curl -s \
  -H "Authorization: $UNLEASH_ADMIN_TOKEN" \
  "$UNLEASH_URL/api/admin/projects/default/features")

# API 오류 체크 ("features" 키가 없으면 에러 응답)
if ! echo "$RESPONSE" | grep -q '"features"'; then
  echo "ERROR: Unleash API 오류 응답:"
  echo "$RESPONSE"
  echo ""
  echo "확인 사항:"
  echo "  1. Docker가 실행 중인지 확인: docker ps | grep unleash"
  echo "  2. Unleash URL 확인: $UNLEASH_URL"
  echo "  3. Admin Token 확인"
  exit 1
fi

# features 배열에서 flag name만 추출
# feature 객체: "name" 뒤에 "createdAt" 존재
# environment 객체: "name" 뒤에 "enabled" 존재 → 이걸로 구분
UNLEASH_FLAGS=$(echo "$RESPONSE" \
  | tr '{' '\n' \
  | grep '"name"' \
  | grep '"createdAt"' \
  | grep -o '"name":"[^"]*"' \
  | sed 's/"name":"//;s/"//' \
  | sort -u)

if [ -z "$UNLEASH_FLAGS" ]; then
  echo "ERROR: Unleash에 등록된 flag가 없습니다."
  exit 1
fi

echo "Unleash 등록 flag:"
echo "$UNLEASH_FLAGS" | while read -r flag; do echo "  - $flag"; done

# ── 2. 소스코드에서 flag 참조 추출 ─────────────────────────
echo ""
echo "[2/3] 소스코드에서 flag 참조 스캔 중..."

# getBooleanValue("flag-name") 패턴 추출 (테스트 코드 제외)
CODE_FLAGS=$(grep -rn 'getBooleanValue\s*(\s*"[^"]*"' "$SOURCE_DIR/main" \
  | grep -o '"[^"]*"' \
  | tr -d '"' \
  | sort -u)

echo "코드 내 참조 flag:"
echo "$CODE_FLAGS" | while read -r flag; do echo "  - $flag"; done

# ── 3. 비교 및 결과 출력 ────────────────────────────────────
echo ""
echo "[3/3] 비교 결과"
echo "--------------------------------------"

ORPHAN_COUNT=0
UNUSED_COUNT=0

# ORPHAN: 코드에 있지만 Unleash에 없는 flag
echo ""
echo "[ORPHAN] 코드에 있으나 Unleash에 없는 flag (삭제됐는데 코드에 잔존):"
while IFS= read -r flag; do
  if ! echo "$UNLEASH_FLAGS" | grep -qx "$flag"; then
    # 파일/라인 위치도 함께 출력
    echo "  ⚠️  $flag"
    grep -rn "\"$flag\"" "$SOURCE_DIR" | while read -r line; do
      echo "      $line"
    done
    ORPHAN_COUNT=$((ORPHAN_COUNT + 1))
  fi
done <<< "$CODE_FLAGS"

if [ "$ORPHAN_COUNT" -eq 0 ]; then
  echo "  없음"
fi

# UNUSED: Unleash에 있지만 코드에 없는 flag
echo ""
echo "[UNUSED] Unleash에 있으나 코드에 없는 flag (dead flag 후보):"
while IFS= read -r flag; do
  if ! echo "$CODE_FLAGS" | grep -qx "$flag"; then
    echo "  ℹ️  $flag"
    UNUSED_COUNT=$((UNUSED_COUNT + 1))
  fi
done <<< "$UNLEASH_FLAGS"

if [ "$UNUSED_COUNT" -eq 0 ]; then
  echo "  없음"
fi

# ── Pushgateway로 메트릭 전송 ───────────────────────────────
echo ""
echo "[4/4] Prometheus Pushgateway로 메트릭 전송 중..."

# 요약 카운트 전송
cat <<EOF | curl -s --data-binary @- "$PUSHGATEWAY_URL/metrics/job/flag-reference-check"
# HELP flag_orphan_count 코드에 있으나 Unleash에 없는 flag 수 (삭제됐는데 코드에 잔존)
# TYPE flag_orphan_count gauge
flag_orphan_count $ORPHAN_COUNT
# HELP flag_unused_count Unleash에 있으나 코드에 없는 flag 수 (dead flag 후보)
# TYPE flag_unused_count gauge
flag_unused_count $UNUSED_COUNT
EOF

# ORPHAN flag별 상세 전송 (flag_key 라벨)
while IFS= read -r flag; do
  if [ -n "$flag" ] && ! echo "$UNLEASH_FLAGS" | grep -qx "$flag"; then
    cat <<EOF | curl -s --data-binary @- "$PUSHGATEWAY_URL/metrics/job/flag-reference-check/flag_key/$flag"
# HELP flag_orphan_info 코드에 잔존하는 삭제된 flag
# TYPE flag_orphan_info gauge
flag_orphan_info{flag_key="$flag"} 1
EOF
  fi
done <<< "$CODE_FLAGS"

# UNUSED flag별 상세 전송 (flag_key 라벨)
while IFS= read -r flag; do
  if [ -n "$flag" ] && ! echo "$CODE_FLAGS" | grep -qx "$flag"; then
    cat <<EOF | curl -s --data-binary @- "$PUSHGATEWAY_URL/metrics/job/flag-reference-check/flag_key/$flag"
# HELP flag_unused_info Unleash에 있으나 코드에 없는 flag
# TYPE flag_unused_info gauge
flag_unused_info{flag_key="$flag"} 1
EOF
  fi
done <<< "$UNLEASH_FLAGS"

echo "Pushgateway 전송 완료: $PUSHGATEWAY_URL"

# ── 최종 요약 ───────────────────────────────────────────────
echo ""
echo "======================================"
echo " 요약"
echo "  ORPHAN (코드 잔존): $ORPHAN_COUNT 건"
echo "  UNUSED (미참조)   : $UNUSED_COUNT 건"
echo "======================================"

# ORPHAN이 있으면 exit 1 → Jenkins에서 빌드 실패로 처리 가능
if [ "$ORPHAN_COUNT" -gt 0 ]; then
  echo ""
  echo "삭제된 flag가 코드에 잔존합니다. 코드 정리 후 재실행하세요."
  exit 1
fi

exit 0
