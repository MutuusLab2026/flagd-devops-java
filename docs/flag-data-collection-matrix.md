# Feature Flag 수집 데이터 요건 매트릭스

feature flag 플랫폼에서 수집이 필요한 데이터를 카테고리별로 정리하고, OTel(flagd 기반) 및 Unleash에서의 구현 가능 여부를 비교한 문서입니다.

범용 데이터 요소만 대상으로 하며, 도메인 특화·Feature 종속적인 항목(카테고리 6)은 수집 범위에서 제외합니다.

---

## 1. 변경 이력 / 감사 로그

| 필요 데이터 | 활용 상황 | OTel | Unleash |
| --- | --- | --- | --- |
| **flag 변경 로그**<br>(변경 주체·시점·환경·대상) | flag churn 추적, 릴리즈 직전 급격한 토글 증가 감지, 장애 RCA에서 변경 원인 확인 | ❌ 구조적 불가<br>OTel은 runtime evaluation telemetry 범위. 설정 변경 audit log 미지원 | ✅ 구현됨<br>event log에 createdAt, createdBy, featureName, project, environment 포함 |
| **변경 전/후 diff** | 변경 내용 검토, 롤백 판단 | ❌ 구조적 불가<br>OTel은 runtime evaluation telemetry 범위. 설정 변경 이력 기록 미지원 | ✅ 구현됨<br>preData, data 필드로 변경 전/후 상태 제공 |
| **이벤트 타입**<br>(enable, disable, archive, rule update 등) | 이벤트 패턴 분석, policy 개선 | ❌ 구조적 불가<br>OTel은 runtime evaluation telemetry 범위. 제어 플레인의 변경 이벤트 분류 미지원 | ✅ 구현됨<br>feature-environment-enabled/disabled 등 이벤트 타입 분류 |
| **변경 대상 메타데이터**<br>(project, environment, team/owner, tag) | 팀별 변경 통제 강화 필요 여부 판단, ownership 재정비 | ❌ 구조적 불가<br>OTel은 runtime evaluation telemetry 범위. 제어 플레인 수준의 메타데이터 미지원 | ✅ 구현됨 (제한적)<br>project, environment 포함. team/owner는 Pro/Enterprise 전용 |

---

## 2. 런타임 평가 / 노출량

| 필요 데이터 | 활용 상황 | OTel | Unleash |
| --- | --- | --- | --- |
| **flag evaluation 이벤트**<br>(flag key, 시점, 환경/SDK/app) | 핵심 flag vs dormant flag 구분 | ✅ 구현됨<br>feature_flag.flagd.impression metric으로 flag_key, provider_name 라벨 포함 | ✅ 구현됨<br>flag별 평가 이벤트 수집 |
| **평가 결과**<br>(variation 또는 enabled/disabled) | rollout reach 확인, 특정 variation 노출 빈도 측정 | ✅ 구현됨<br>variant 라벨로 반환된 variation 포함 | ✅ 구현됨<br>enabled/disabled, variant 노출량 집계 |
| **평가량 집계**<br>(flag별·variation별·시간 구간별 count) | 트래픽 급감/급증 감지, "사실상 사용되지 않는 flag" 탐색 | ✅ 구현됨<br>Prometheus counter + Grafana로 시간 구간별 집계 가능 | ✅ 구현됨<br>usage metrics로 시간 구간별 집계 제공 |
| **평가 맥락**<br>(environment, appName, SDK version 등) | SDK 버전별 이상 현상, 환경별 트래픽 비교 | ✅ 구현됨<br>service.name, app.version, flag.environment 라벨 | ✅ 구현됨<br>appName, SDK version, environment 자동 포함 |

---

## 3. 평가 결과 세부 속성 / 텔레메트리 / 추적 맥락

| 필요 데이터 | 활용 상황 | OTel | Unleash |
| --- | --- | --- | --- |
| **평가 결과 상세 사유 (reason)**<br>(rule match, default, disabled, fallback 등) | fallback·default path 급증 감지, rule 매칭 여부 검증 | ✅ 구현됨<br>FlagEvaluationDetails.getReason() → flag.reason 라벨 | ⚠️ 구현됨 (제한적)<br>enabled/disabled 결과만. rule match 세부 사유 미노출 |
| **추적용 span/trace** | evaluation 경로 추적, 지연 발생 단계 분석 | ⚠️ 구현됨 (제한적)<br>OTEL_TRACES_EXPORTER=otlp + Collector traces 파이프라인 활성화<br>Grafana 시각화는 Tempo/Jaeger 추가 필요 | ❌ 구조적 불가<br>Unleash SDK는 trace/span 미생성 |
| **평가 단위 메타데이터**<br>(service, environment, version) | SDK 버전별 이상 현상 집중 여부, 업그레이드 우선순위 결정 | ✅ 구현됨<br>service.name + flag.environment + app.version 라벨 | ✅ 구현됨<br>appName, SDK version, environment 자동 포함 |
| **평가 단위 메타데이터**<br>(owner, team) | 팀 단위 평가량 차이 분석, flag 남용 여부 확인 | ❌ 구조적 불가<br>OTel semantic convention에 owner·team 속성 미정의. 커스텀 attribute 추가는 가능하나 플랫폼 표준 미지원 | ❌ OSS 구조적 불가<br>Pro/Enterprise 전용 |
| **평가 컨텍스트**<br>(user key, context kind, appName 등) | 장애 재현 시 어떤 평가 조건에서 문제가 났는지 분석 | ⚠️ 구현됨 (제한적)<br>context key 일부 포함. 전체 context 직렬화는 커스텀 구현 필요 | ⚠️ 구현됨 (제한적)<br>userId, appName 포함. context kind 등은 제한적 |
| **성능 관련 필드**<br>(처리 시간, 호출 경로, 오류 여부) | evaluation path latency 문제 탐지 | ✅ 구현됨<br>OTel histogram으로 evaluation duration 측정 가능 | ❌ 미지원<br>SDK 수준 latency metric 미제공 |

---

## 4. 생명주기 / stale / technical debt / cleanup readiness

| 필요 데이터 | 활용 상황 | OTel | Unleash |
| --- | --- | --- | --- |
| **flag 현재 상태**<br>(active, launched, stale, archived 등) | 오래 살아남은 임시 flag 식별, cleanup 우선순위화 | ❌ 구조적 불가<br>OTel은 runtime metric. flag 상태 메타데이터 미지원 | ✅ 구현됨<br>lifecycle stage 관리 (pre-live, live, complete 등) |
| **최근 변경/toggle 시점** | 변경 없는 stale flag 탐지 | ❌ 구조적 불가<br>OTel은 evaluation 시점 metric만 수집. flag 설정의 마지막 변경 시점은 제어 플레인 정보로 미포함 | ✅ 구현됨<br>event log 기반으로 마지막 변경 시점 조회 가능 |
| **최근 N일 평가 여부 / traffic 유무** | dormant flag 탐색, 제거 대상 선정 | ⚠️ 파생 가능 (제한적)<br>Prometheus 메트릭에서 최근 평가량 조회 가능.<br>플랫폼 수준의 zero-traffic 판단은 별도 구현 필요 | ✅ 구현됨<br>usage metrics 기반으로 최근 평가 없는 flag 탐지 가능 |
| **variation serving 편중 여부**<br>(하나의 variation만 계속 서빙) | 사실상 종료된 flag 판단 | ⚠️ 파생 가능 (제한적)<br>Prometheus variation별 count 비교로 추론 가능.<br>플랫폼 내장 판단 기능 없음 | ⚠️ 파생 가능 (제한적)<br>usage metrics 집계로 추론 가능.<br>내장 판단 기능 없음 |
| **기술 부채 판단용 메타데이터**<br>(owner, created date, temporary/permanent, lifecycle stage) | technical debt 감소, lifecycle 정책 개선 | ❌ 구조적 불가<br>owner·created date·lifecycle stage는 제어 플레인 메타데이터. OTel evaluation metric 범위 밖 | ✅ 구현됨<br>technical debt analytics 제공. created date, lifecycle stage 포함 |

---

## 5. 코드 참조 / 정적 사용 흔적

| 필요 데이터 | 활용 상황 | OTel | Unleash |
| --- | --- | --- | --- |
| **코드 내 flag 참조 정보**<br>(flag key가 어디서 참조되는지) | 런타임 평가 없어도 코드 잔존 여부 확인 | ❌ 구조적 불가<br>OTel은 runtime telemetry. 정적 코드 분석 범위 아님 | ✅ 구현됨<br>`check-flag-references.sh`가 `getBooleanValue("flag-key")` 패턴을 grep 스캔하여 코드 내 참조 flag 목록 추출 |
| **파일/라인 수준 위치 정보**<br>(repository, file path, line number) | cleanup 전 수정 대상 파일 식별 | ❌ 구조적 불가<br>정적 분석 도구 영역. OTel은 런타임 telemetry만 수집 | ⚠️ 구현됨 (제한적)<br>`grep -rn` 결과로 file:line 위치는 콘솔에 출력되나, Prometheus로는 전송되지 않음. 저장·조회 불가 |
| **삭제된 flag와 코드 참조 매핑** | 삭제 후 장애 예방, 코드 잔존 경고 | ❌ 구조적 불가<br>정적 분석 도구 영역. OTel은 런타임 telemetry만 수집 | ✅ 구현됨<br>Unleash 등록 목록과 코드 스캔 결과를 비교해 ORPHAN(플랫폼에서 삭제됐으나 코드 잔존) 판정. `flag_orphan_info{flag_key}` 메트릭으로 Prometheus 전송, ORPHAN 발견 시 빌드 실패 |
| **코드 변경 단위 정보**<br>(PR, commit과 flag 연관) | flag 제거 순서 계획, cleanup 실행 가능성 판단 | ❌ 구조적 불가<br>PR·commit 연관 정보는 SCM 영역. OTel 수집 범위 밖 | ❌ 미구현<br>Jenkins 빌드 단위로 실행되나 PR·commit과의 연관 정보는 수집하지 않음 |

### 구현 상세

`scripts/check-flag-references.sh`와 Jenkins 파이프라인으로 구현되어 있으며, SonarQube는 코드 품질·커버리지 역할을 담당하고 flag 참조 탐지는 별도 스크립트가 처리한다.

**동작 방식**

1. Unleash Admin API(`GET /api/admin/projects/default/features`)로 등록된 flag 목록 조회
2. `grep -rn 'getBooleanValue\s*(\s*"[^"]*"' src/main`으로 소스코드 스캔하여 참조 중인 flag key 추출 (테스트 코드 제외)
3. 두 목록을 비교해 ORPHAN / UNUSED 판정
   - **ORPHAN**: 코드에는 있으나 Unleash에 없는 flag (삭제됐는데 코드 미정리) → `exit 1`로 빌드 실패
   - **UNUSED**: Unleash에는 있으나 코드에 없는 flag (dead flag 후보) → 경고만, 빌드 계속
4. 결과를 Prometheus Pushgateway로 전송
   - `flag_orphan_count` / `flag_unused_count`: 집계 카운트
   - `flag_orphan_info{flag_key="..."}` / `flag_unused_info{flag_key="..."}`: flag별 상세

**실행 시점**

- 메인 빌드 파이프라인(`Jenkinsfile`): 매 빌드마다 SonarQube 분석 직후 실행
- 모니터링 파이프라인(`Jenkinsfile.flag-monitor`): 매일 09:00 독립 실행

**제약**

- `getBooleanValue(...)` 패턴만 감지. 동적으로 생성된 flag key나 다른 SDK 호출 패턴은 탐지 불가
- 파일/라인 위치 정보는 콘솔 출력에만 남고 Prometheus에는 저장되지 않음