# flagd-devops-java

OpenFeature + flagd 기반 Feature Flag 데모 애플리케이션.
Mapbox 지도 탐색 이벤트를 OpenTelemetry로 수집하고, OTel Collector 콘솔에서 실시간 로그를 확인할 수 있습니다.

---

## 사전 요구사항

| 도구 | 비고 |
|------|------|
| Docker Desktop | 반드시 실행 중이어야 함 |
| Java 21 | 로컬 개발 시에만 필요 |

> Docker Desktop 하나만 켜져 있으면 나머지는 자동으로 처리됩니다.

---

## 실행 방법

### 1. 전체 스택 실행

```bash
docker-compose up --build
```

최초 실행 시 `otel-collector` 이미지(약 300MB)를 Docker Hub에서 Pull합니다.
두 번째 실행부터는 캐시가 적용되어 빠르게 시작됩니다.

### 2. 서비스 구성

| 서비스 | 주소 | 설명 |
|--------|------|------|
| 앱 (Spring Boot) | http://localhost:8080 | Mapbox 지도 UI |
| OTel Collector | 4318 (내부) | OTLP HTTP 수신 |
| flagd | 8013 (내부) | Feature Flag 서버 |

### 3. 로그 모니터링

터미널을 두 개 열어두는 것을 권장합니다.

```bash
# [터미널 1] OTel Collector 로그 실시간 확인
docker-compose logs -f otel-collector

# [터미널 2] 전체 서비스 로그 확인 (선택)
docker-compose logs -f
```

### 4. 지도 탐색 로그 확인

1. 브라우저에서 http://localhost:8080 접속
2. 지도를 드래그하거나 줌 인/아웃
3. **최대 5초 후** OTel Collector 콘솔에 아래 형식의 로그 출력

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
    timestamp   : 2026-03-25T10:30:05Z
```

---

## 아키텍처

```
[브라우저 - Mapbox GL JS]
  지도 이동 시 5초마다 POST /api/map-telemetry
          │
          ▼
[Spring Boot - :8080]
  MapTelemetryController
    → Nominatim API (역지오코딩: 좌표 → 지역명)
    → SLF4J 구조화 로그
          │
          ▼
[Logback → OTel Logback Appender]
          │  OTLP HTTP (:4318)
          ▼
[OTel Collector]
  콘솔(debug) 출력

[flagd]
  navigation-3d / night-mode 플래그 평가
  → /ui-config 응답에 반영 (5초 폴링)
```

---

## Feature Flags

`flags.flagd.json` 파일에서 플래그 값을 변경하면 지도 UI에 실시간 반영됩니다.

| 플래그 | 기본값 | 효과 |
|--------|--------|------|
| `navigation-3d` | `on` | 3D 건물 레이어 표시 / 카메라 pitch 60도 |
| `night-mode` | `off` | 다크 테마 + 야간 지도 스타일 전환 |

```json
{
  "flags": {
    "navigation-3d": { "defaultVariant": "on" },
    "night-mode":    { "defaultVariant": "off" }
  }
}
```

> 플래그 파일 수정 후 별도 재시작 없이 5초 내 자동 반영됩니다.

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
