# flagd-devops-java

OpenFeature + flagd 기반 Feature Flag 데모 애플리케이션.
Mapbox 지도 탐색 이벤트와 **Feature Flag 평가 횟수**를 OpenTelemetry로 수집하고,
OTel Collector 콘솔 및 Prometheus(`localhost:8889/metrics`)에서 실시간 확인할 수 있습니다.

---

## 사전 요구사항

| 도구 | 비고 |
|------|------|
| Docker Desktop | 반드시 실행 중이어야 함 |
| Java 21 | 로컬 개발 시에만 필요 |

> Docker Desktop 하나만 켜져 있으면 나머지는 자동으로 처리됩니다.

---

## 실행 방법

### 1. 환경 변수 설정

```bash
# application.yml.example 을 복사 후 실제 값 입력
cp src/main/resources/application.yml.example src/main/resources/application.yml
```

`application.yml`은 `.gitignore` 처리되어 있어 커밋되지 않습니다.

### 2. 전체 스택 실행

```bash
docker-compose up --build
```

최초 실행 시 `otel-collector` 이미지(약 300MB)를 Docker Hub에서 Pull합니다.
두 번째 실행부터는 캐시가 적용되어 빠르게 시작됩니다.

### 3. 서비스 구성

| 서비스 | 외부 포트 | 설명 |
|--------|-----------|------|
| 앱 (Spring Boot) | `8080` | Mapbox 지도 UI |
| OTel Collector — OTLP | `4318` | OTLP HTTP 수신 |
| OTel Collector — Prometheus | `8889` | Prometheus scrape endpoint |
| flagd | 내부 전용 | Feature Flag 서버 |

---

## 결과 확인

### A. 지도 탐색 로그

1. 브라우저에서 http://localhost:8080 접속
2. 지도를 드래그하거나 줌 인/아웃
3. **최대 5초 후** OTel Collector 콘솔에 로그 출력

```bash
docker-compose logs -f otel-collector
```

```
LogRecord #0
  Body       : [MAP_TELEMETRY] region=Jongno-gu | zoom=14.5 (neighborhood)
  Attributes :
    event       : map_view
    region      : Jongno-gu
    zoom_level  : neighborhood
    zoom_value  : 14.50
    lat         : 37.566500
    lng         : 126.978000
```

---

### B. Feature Flag 평가 횟수 메트릭

브라우저가 `/ui-config`를 5초마다 폴링하면 flag가 평가되고 OTel Counter가 누적됩니다.
**15초마다** OTel Collector로 전송됩니다.

```bash
# Prometheus endpoint 직접 확인
curl http://localhost:8889/metrics | grep feature_flag_feature_flag_evaluation_count
```

실제 출력 예시:

```
# HELP feature_flag_feature_flag_evaluation_count_total Feature flag evaluation count by flag key and variant
# TYPE feature_flag_feature_flag_evaluation_count_total counter
feature_flag_feature_flag_evaluation_count_total{
  flag_key="navigation-3d",
  flag_value="false",
  flag_variant="off",
  service_name="flagd-devops-java",
  telemetry_sdk_language="java"
} 21
feature_flag_feature_flag_evaluation_count_total{
  flag_key="night-mode",
  flag_value="true",
  flag_variant="on",
  service_name="flagd-devops-java",
  telemetry_sdk_language="java"
} 21
```

**label 설명:**

| label | 의미 |
|-------|------|
| `flag_key` | 평가된 flag 이름 |
| `flag_variant` | 평가 결과 variant (`on` / `off` / `error`) |
| `flag_value` | 평가 결과 값 (`true` / `false`) |
| `service_name` | 서비스 식별자 (Grafana 필터링 용도) |

> flag 값을 바꾸면 새로운 variant label로 별도 집계가 시작되어 변경 이력을 추적할 수 있습니다.

---

## 아키텍처

```
[브라우저 - Mapbox GL JS]
  ① 5초마다 POST /api/map-telemetry   →  지도 좌표 전송
  ② 5초마다 GET  /ui-config           →  feature flag 평가 트리거
         │
         ▼
[Spring Boot - :8080]
  ┌─ MapTelemetryController
  │    → Nominatim API (역지오코딩: 좌표 → 지역명)
  │    → SLF4J 구조화 로그 (Logback → OTel Appender)
  │
  └─ UiConfigController
       → client.getBooleanValue("navigation-3d")
       → client.getBooleanValue("night-mode")
              │
              ▼ OpenFeature Hook (FlagUsageHook)
         OTel Counter +1
           flag.key / flag.variant / flag.value
         │
         ▼
[OTel SDK (OTLP HTTP → :4318)]
         │
         ▼
[OTel Collector]
  ├─ logs pipeline    → debug exporter (콘솔 출력)
  └─ metrics pipeline → debug exporter (콘솔 출력)
                      → prometheus exporter (:8889)

[flagd - 내부]
  navigation-3d / night-mode / welcome-message 평가
```

---

## Feature Flags

`flags.flagd.json` 파일에서 플래그 값을 변경하면 지도 UI에 **재시작 없이 5초 내** 반영됩니다.

| 플래그 | 기본값 | 효과 |
|--------|--------|------|
| `navigation-3d` | `on` | 3D 건물 레이어 + 카메라 pitch 60도 |
| `night-mode` | `off` | 다크 테마 + 야간 지도 스타일 |
| `welcome-message` | `off` | `/hello` 응답 문구 변경 |

---

## zoom 레벨 분류 기준

| zoom 범위 | 분류 | 지리 단위 |
|-----------|------|----------|
| < 6 | country | 국가 |
| 6 ~ 7 | state | 광역시/도 |
| 8 ~ 9 | city | 시/군 |
| 10 ~ 11 | district | 구/군 |
| 12 ~ 13 | neighborhood | 동/읍 |
| 14 ~ 15 | street | 거리 |
| ≥ 16 | building | 건물 |

---

## 종료

```bash
docker-compose down
```
