# flagd-devops-java

OpenFeature + Unleash 기반 Feature Flag 데모 애플리케이션.
Flag 평가 메트릭을 OpenTelemetry로 수집하고 Prometheus + Grafana로 시각화합니다.

---

## 아키텍처

```
[브라우저 - Mapbox GL JS]
  ① 5초마다 GET  /ui-config    →  feature flag 평가 트리거
  ② 5초마다 POST /api/map-telemetry  →  지도 좌표 전송
         │
         ▼
[Spring Boot :8080]
  ┌─ UiConfigController
  │    → OpenFeature.getBooleanValue("navigation-3d")
  │    → OpenFeature.getBooleanValue("night-mode")
  │           │
  │           ▼ FlagUsageHook (OpenFeature Hook)
  │        OTel Counter / Histogram 기록
  │           flag.key / flag.variant / flag.reason / flag.environment
  │           app.version / user.id / evaluation.latency
  │
  └─ FlagChangeListener
       → flag 변경 감지 시 OTel 구조화 로그 기록
       → last.toggle.timestamp Gauge 갱신
         │
         ▼
[OTel SDK] ──OTLP HTTP──▶ [OTel Collector :4318]
                                │
                    ┌───────────┼───────────┐
                    ▼           ▼           ▼
               Prometheus    Tempo       debug
               exporter    exporter    (콘솔)
               (:8889)     (trace)
                    │           │
                    ▼           ▼
              [Prometheus]  [Tempo]
                    │           │
                    └─────┬─────┘
                          ▼
                      [Grafana :3000]

[Unleash :4242] ──────────────────▶ [Spring Boot]
  flag 관리 UI                    UnleashProvider
  on/off 토글                     SDK 폴링 (15s)
```

---

## 서비스 구성

| 서비스 | 포트 | 설명 |
|--------|------|------|
| Spring Boot 앱 | `8080` | Mapbox 지도 UI + API |
| Unleash | `4242` | Feature Flag 관리 UI (admin / unleash4all) |
| OTel Collector (OTLP) | `4318` | 앱 → Collector 메트릭/로그/트레이스 수신 |
| OTel Collector (Prometheus) | `8889` | Prometheus scrape endpoint |
| Prometheus | `9090` | 메트릭 저장 및 쿼리 |
| Grafana | `3000` | 모니터링 대시보드 (admin / admin) |
| Tempo | `3200` | Trace 저장 및 쿼리 |

---

## 사전 요구사항

| 도구 | 비고 |
|------|------|
| Docker Desktop | 반드시 실행 중이어야 함 |
| Java 21 | 로컬 빌드 시에만 필요 |

---

## 실행 방법

### 1. 환경 변수 설정

```bash
cp src/main/resources/application.yml.example src/main/resources/application.yml
```

`application.yml`은 `.gitignore` 처리되어 있어 커밋되지 않습니다.
Mapbox 토큰 등 필요한 값을 채워넣습니다.

### 2. 빌드 및 실행

```bash
./gradlew build -x test
docker-compose up -d --build
```

### 3. Unleash 초기 설정

1. http://localhost:4242 접속 (admin / unleash4all)
2. Default 프로젝트에서 아래 flag 생성

| Flag 이름 | 설명 |
|-----------|------|
| `navigation-3d` | 3D 지도 모드 활성화 |
| `night-mode` | 다크 테마 적용 |
| `welcome-message` | `/hello` 응답 문구 변경 |

### 4. 종료

```bash
docker-compose down        # 컨테이너만 종료 (데이터 유지)
docker-compose down -v     # 컨테이너 + 볼륨 삭제 (데이터 초기화)
```

---

## Feature Flags

Unleash UI에서 flag를 토글하면 SDK 폴링 주기(최대 15초) 이내에 앱에 반영됩니다.

| Flag | 효과 |
|------|------|
| `navigation-3d` | 3D 건물 레이어 + 카메라 pitch 60도 |
| `night-mode` | 다크 테마 + 야간 지도 스타일 |
| `welcome-message` | `/hello` 엔드포인트 응답 문구 변경 |

---

## 수집 메트릭

### evaluation.count (Counter)

Flag 평가 1회마다 누적. Prometheus 이름: `feature_flag_evaluation_count_total`

| 라벨 | 설명 |
|------|------|
| `flag_key` | 평가된 flag 이름 |
| `flag_variant` | 평가 결과 variant (`on` / `off` / `error`) |
| `flag_value` | 평가 결과 값 (`true` / `false`) |
| `flag_reason` | 평가 경로 (`TARGETING_MATCH` / `DEFAULT` / `DISABLED` 등) |
| `flag_environment` | 평가 환경 (`production` / `development`) |
| `app_version` | 애플리케이션 버전 |
| `user_id` | 요청 사용자 식별자 |

### evaluation.latency (Histogram)

Flag 평가 지연 시간(ms). Prometheus 이름: `feature_flag_evaluation_latency_milliseconds`

| 라벨 | 설명 |
|------|------|
| `flag_key` | 평가된 flag 이름 |
| `flag_variant` | 평가 결과 variant |
| `flag_environment` | 평가 환경 |
| `error` | 에러 여부 (`true` / `false`) |

### last.toggle.timestamp (Gauge)

Flag가 마지막으로 변경된 Unix epoch 초. Prometheus 이름: `feature_flag_last_toggle_timestamp_seconds`

> 앱 실행 중 Unleash에서 flag를 토글한 후 `/ui-config` 또는 `/hello` 호출 시 갱신됩니다.

---

## Grafana 대시보드

http://localhost:3000 (admin / admin) → Feature Flag Dashboard

| 섹션 | 주요 패널 |
|------|-----------|
| **실시간 모니터링** | Flag별 초당 평가 요청 수, 에러 수, Collector 상태, 누적 횟수 |
| **평가 결과 분석** | Flag별 on/off 분포(파이차트), Reason별 분포 |
| **성능 모니터링** | p50/p95/p99 latency, Flag별 p95, 정상 vs 에러 latency 비교 |
| **사용량 & 생명주기** | 누적/24h/5분 평가량, Rollout Rate, 마지막 Toggle 시점 |
| **버전 / 배포 추적** | App version별 평가 추이 및 에러 비율 |

---

## 엔드포인트

| 엔드포인트 | 설명 |
|-----------|------|
| `GET /ui-config` | `navigation-3d`, `night-mode` flag 평가 후 지도 설정 반환 |
| `GET /hello` | `welcome-message` flag 평가 후 응답 문구 반환 |
| `POST /api/map-telemetry` | 지도 좌표 수신 및 역지오코딩 로그 기록 |

---

## 기술 스택

| 분류 | 기술 |
|------|------|
| Feature Flag | [OpenFeature](https://openfeature.dev/) SDK (Java) + [Unleash](https://getunleash.io/) Provider |
| 메트릭/로그/트레이스 수집 | OpenTelemetry SDK + OTel Collector |
| 메트릭 저장 | Prometheus |
| 트레이스 저장 | Grafana Tempo |
| 시각화 | Grafana |
| 백엔드 | Spring Boot 3, Java 21 |
