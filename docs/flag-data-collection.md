# Feature Flag 운영 데이터 수집 가이드

feature flag 플랫폼에서 수집 가능한 데이터 유형과 각 데이터로 얻을 수 있는 운영 인사이트를 정리한 문서입니다.

---

## 1. 변경 이력 / 감사 로그

### 실제 사례 (팩트)

Unleash는 event log에서 `feature-environment-enabled`, `feature-environment-disabled` 같은 이벤트를 기록하고, 검색/필터/CSV·JSON export를 지원합니다. LaunchDarkly는 change history에서 변경 주체, 시점, diff를 제공합니다.

### 가능성 (추론)

이 데이터로 flag의 반복 on/off churn, 특정 팀/환경에서의 잦은 변경, 릴리즈 직전 급격한 토글 증가, 사고 직전의 설정 변경 등을 추적할 수 있습니다.

이런 분석은 다음 같은 의사결정에 도움됩니다.

- 어떤 flag가 운영상 불안정한지 판단
- 특정 팀/서비스의 변경 통제 강화 필요 여부 판단
- 장애 RCA에서 "변경이 원인이었는지" 확인
- 승인 프로세스, ownership, change freeze 정책 개선

### 이를 위해 필요한 데이터

**flag나 관련 리소스의 변경 로그**
- 어떤 flag가 바뀌었는지
- 언제 바뀌었는지
- 누가 바꿨는지
- 어느 환경에서 바뀌었는지
- 무엇이 어떻게 바뀌었는지 (ON/OFF, rule 변경, targeting 변경, variation 변경 등)

**변경 전/후 상태 비교 정보 (diff)**
- 어떤 값이 무엇에서 무엇으로 바뀌었는지

**이벤트 타입**
- enable, disable, archive, stale-on, stale-off, rule update, rollout change 같은 이벤트 종류

**변경 대상의 메타데이터**
- project, environment, team/owner, tag, resource type 등

### 해당 데이터의 실제 예시

**예: LaunchDarkly - change history**
feature flag 등 리소스의 환경별 변경 running log. 개별 entry에 member, resource, environment, date, included changes, diff가 포함됨.

**예: Unleash - event log**
type, createdAt, createdBy, featureName, project, environment, preData, data, summary 등을 포함하는 이벤트 로그.

---

## 2. 런타임 평가 / 노출량

### 실제 사례 (팩트)

LaunchDarkly는 flag evaluation count를 보여 주고, Unleash는 enabled/disabled 평가 횟수와 variant 노출을 usage metrics로 집계합니다. Flagsmith도 per-flag analytics로 SDK 내 평가 빈도를 보여 줍니다.

### 가능성 (추론)

이 데이터로 다음을 볼 수 있습니다.

- 실제로 많이 호출되는 핵심 flag와 거의 쓰이지 않는 dormant flag
- 특정 variation이 얼마나 많이 노출되는지
- rollout reach가 의도대로 진행되는지
- 특정 환경에서 트래픽 급감/급증이 있는지
- "최근 1년 동안 사실상 켜져 사용된 적이 없는 flag" 후보 탐색

이런 분석은 다음 의사결정에 도움됩니다.

- 제거 대상 flag 선정
- rollout 상태 점검
- 운영 중인 flag 수 축소
- 비용/복잡도 감소
- 실사용 기준의 ownership 재정비

### 이를 위해 필요한 데이터

**flag evaluation 이벤트**
- 어떤 flag가 평가되었는지
- 언제 평가되었는지
- 어떤 환경/SDK/app에서 평가되었는지

**평가 결과**
- enabled/disabled 또는 어떤 variation이 반환되었는지

**평가량 집계**
- flag별 evaluation count
- variation별 count
- 시간 구간별 count

**노출(exposure) 또는 treatment 할당 정보**
- 사용자/컨텍스트가 실제로 어떤 variation을 받았는지

**평가 맥락**
- environment, appName, SDK version, traffic type, context kind 등

### 해당 데이터의 실제 예시

**예: Unleash - usage metrics**
각 flag가 일정 시간 구간에 enabled/disabled로 몇 번 평가됐는지, variant가 몇 번 노출됐는지 저장.

**예: LaunchDarkly - flag evaluations**
각 variation을 서로 다른 context가 몇 번 받았는지 보여 주는 데이터.

**예: Harness FME - impressions**
visitor가 treatment를 할당받을 때 생성되는 데이터로 split name, treatment, environment, SDK/version 등이 포함됨.

---

## 3. 평가 결과 세부 속성 / 텔레메트리 / 추적 맥락

### 실제 사례 (팩트)

flagd는 `feature_flag.flagd.impression`, `feature_flag.flagd.result.reason` 같은 metrics와 traces를 제공하고, GO Feature Flag는 OpenTelemetry span attributes로 flag key, variation, user key, metadata 등을 내보냅니다.

### 가능성 (추론)

이 데이터로 다음을 볼 수 있습니다.

- 특정 reason 급증 (예: fallback, default, disabled path 증가)
- 특정 SDK version이나 환경에서 이상 현상 집중 여부
- evaluation path latency 문제
- owner/team/version 단위 평가량 차이
- 장애 재현 시 어떤 평가 조건에서 문제가 났는지

이런 분석은 다음 의사결정에 도움됩니다.

- SDK 업그레이드 우선순위 결정
- fallback 남용 여부 확인
- 특정 환경/서비스의 설정 오류 수정
- observability/alerting 설계 개선

### 이를 위해 필요한 데이터

**평가 결과의 상세 사유 (reason)**
- 왜 그 값이 반환됐는지
- rule match, default, disabled, fallback 등

**추적용 span/trace 정보**
- evaluation 경로, 처리 시간, 내부 단계

**평가 단위 메타데이터**
- owner, team, version, environment, service, SDK version 같은 태그

**평가 컨텍스트**
- user key, context kind, traffic type, appName 등

**성능 관련 필드**
- 처리 시간, 호출 경로, 오류 여부

### 해당 데이터의 실제 예시

**예: flagd - feature_flag.flagd.result.reason**
reason별 evaluation 수.

**예: GO Feature Flag - OpenTelemetry span attributes**
`feature_flag.key`, variation, user_key, version, `metadata.*` 등을 span attribute로 수집.

---

## 4. 생명주기 / stale / technical debt / cleanup readiness

### 실제 사례 (팩트)

ConfigCat은 Zombie Flags로 일정 기간 업데이트되거나 toggled되지 않은 flag를 찾고, LaunchDarkly는 stale/ready for code removal/ready to archive 같은 health 상태를 제공합니다. Unleash는 lifecycle stage와 technical debt 관련 analytics를 제공합니다. Statsig는 stale gate reason을 분류합니다.

### 가능성 (추론)

이 데이터로 다음을 식별할 수 있습니다.

- 오래 살아남은 임시 flag
- rollout은 끝났지만 제거되지 않은 flag
- 더 이상 바뀌지 않는데 시스템에 남아 있는 flag
- traffic이 거의 없는 flag
- 하나의 variation만 계속 serving하는 사실상 종료된 flag

이런 분석은 다음 의사결정에 도움됩니다.

- cleanup backlog 우선순위화
- technical debt 감소
- 코드 단순화
- 운영 리스크 축소
- flag lifecycle 정책 개선

### 이를 위해 필요한 데이터

**flag의 현재 상태**
- active, launched, inactive, archived, stale 여부

**최근 변경 여부**
- 마지막 수정 시점
- 마지막 toggle 시점

**최근 평가/노출 여부**
- 최근 N일 동안 평가가 있었는지
- traffic이 있었는지

**variation serving 상태**
- 하나의 variation만 계속 반환되는지
- rollout 완료 여부를 판단할 수 있는 상태

**rollout rate, pass rate, launch 상태**

**기술 부채 판단용 메타데이터**
- owner, created date, temporary/permanent 성격, lifecycle stage

### 해당 데이터의 실제 예시

**예: ConfigCat - zombie flag data**
설정한 기간 동안 업데이트되거나 toggled되지 않은 flag를 찾는 report.

**예: LaunchDarkly - flag health / lifecycle status**
New, Active, Launched, Inactive, stale flag summary, ready for code removal, ready to archive.

**예: Statsig - stale gate reason**
`STALE_PROBABLY_DEAD_CHECK`, `FORGOTTEN`, `NO_RULES`, `ALL_TRUE`, `ALL_FALSE` 등.

---

## 5. 코드 참조 / 정적 사용 흔적

### 실제 사례 (팩트)

LaunchDarkly, Flagsmith, ConfigCat은 code references를 문서화하고 있습니다. 코드 스캔을 통해 flag가 실제로 어디에서 참조되는지 추적합니다.

### 가능성 (추론)

이 데이터로 다음을 알 수 있습니다.

- 런타임 평가가 적더라도 아직 코드에서 참조되고 있는지
- 삭제된 flag가 코드에 남아 있는지
- cleanup 전에 어떤 리포지토리/파일부터 손봐야 하는지

이런 분석은 다음 의사결정에 도움됩니다.

- flag 제거 순서 계획
- stale flag cleanup의 실제 실행 가능성 판단
- 삭제 후 장애 예방
- 코드베이스 유지보수 비용 절감

### 이를 위해 필요한 데이터

**코드 내 flag 참조 정보**
- 어떤 flag key가 어디서 참조되는지

**파일/라인 수준 위치 정보**
- repository, file path, line number

**삭제된 flag와 코드 참조의 매핑**
- 이미 플랫폼에서 없어졌지만 코드에 남아 있는지

**코드 변경 단위 정보**
- PR, deployment, commit과 flag의 연관

### 해당 데이터의 실제 예시

**예: Flagsmith - code references**
repository를 스캔해 file path와 line number 수준의 참조를 업로드.

**예: ConfigCat - code references**
최근 180일 내 deleted flags/settings도 함께 수집해 삭제된 항목의 코드 잔존 참조를 경고할 수 있음.

---

## 6. 결과 이벤트 / 실험·비즈니스·성능 지표

### 실제 사례 (팩트)

LaunchDarkly는 click/page view/custom metric event를 수집해 experimentation과 metrics에 사용하고, Unleash는 request counts, error rates, memory usage 같은 impact metrics를 설명합니다. Harness FME는 clicks, views, purchases, performance data를 metric 계산에 사용합니다. Statsig는 raw events와 exposure/custom events를 기반으로 metric lifts를 보여 줍니다.

### 가능성 (추론)

이 데이터로 다음을 볼 수 있습니다.

- 어떤 flag rollout이 전환율/구매/클릭에 좋은지
- 어떤 variation이 오류율이나 latency를 악화시키는지
- guardrail metric이 깨지는지
- launch를 계속 진행할지 중단할지

이런 분석은 다음 의사결정에 도움됩니다.

- 점진적 rollout 계속 여부
- 기능 출시/중단 결정
- 성능 회귀 대응
- 실험 승자 결정
- safeguard 자동화

### 이를 위해 필요한 데이터

**비즈니스 이벤트**
- click, view, purchase, signup, conversion 등

**성능/운영 지표**
- request count, error rate, latency, memory usage 등

**flag variation과 결과 이벤트의 연결 정보**
- 어떤 variation을 받은 뒤 어떤 결과가 발생했는지

**실험/릴리즈 버전 정보**
- flag version, rollout stage, metric window

**노출 데이터와 결과 데이터의 연결**
- exposure 후 outcome이 발생했는지

### 해당 데이터의 실제 예시

**예: LaunchDarkly - analytics/metric events**
feature evaluation event, click, page view, custom event.

**예: Unleash - impact metrics**
request counts, error rates, memory usage 같은 application-level metrics.

**예: Harness FME - metric input data**
impressions와 events를 기반으로 clicks, views, purchases, performance data를 사용.

**예: Statsig - raw events**
exposure events와 custom events를 수집해 metric lifts에 활용.
