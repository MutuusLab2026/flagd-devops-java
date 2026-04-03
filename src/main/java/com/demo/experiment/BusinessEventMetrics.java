package com.demo.experiment;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 비즈니스 이벤트 OTel 메트릭 컴포넌트.
 *
 * flag variation과 비즈니스 결과(click, view, purchase, signup, conversion 등)를
 * 연결하는 Counter를 기록한다.
 *
 * Prometheus 노출 이름: feature_flag_business_event_count_total
 *   - 라벨: event_type, flag_key, flag_variant, flag_environment
 *
 * 활용:
 *   - 전환율 = business_event_count{event_type="conversion"} / evaluation_count  (flag_key, flag_variant 기준)
 *   - on variant vs off variant 결과 비교로 rollout 계속 여부 판단
 *   - guardrail 이벤트(error, timeout) 급증 시 rollout 중단 기준
 */
@Component
public class BusinessEventMetrics {

    private final LongCounter businessEventCounter;
    private final String environment;

    public BusinessEventMetrics(
            OpenTelemetrySdk openTelemetrySdk,
            @Value("${flag.environment:production}") String environment
    ) {
        this.environment = environment;

        // [지표] business.event.count
        //   - 타입: Counter (단조 증가)
        //   - 의미: flag variant를 받은 사용자에게서 발생한 비즈니스 이벤트 누적 수
        //   - Prometheus 노출 이름: feature_flag_business_event_count_total
        //   - 활용:
        //       rate(…[1m]) by (flag_key, flag_variant, event_type) → 실시간 이벤트 발생률
        //       sum by (flag_key, flag_variant) / evaluation_count  → variant별 전환율
        this.businessEventCounter = openTelemetrySdk.getMeter("feature-flag-demo")
                .counterBuilder("business.event.count")
                .setDescription("Business event count linked to feature flag variant for experiment analysis")
                .setUnit("1")
                .build();
    }

    /**
     * 비즈니스 이벤트 1건을 기록한다.
     *
     * @param eventType   이벤트 유형 (click, view, purchase, signup, conversion 등)
     * @param flagKey     flag 식별자
     * @param flagVariant 사용자가 받은 variant (on/off)
     * @param userId      사용자 식별자
     */
    public void record(String eventType, String flagKey, String flagVariant, String userId) {
        businessEventCounter.add(1, Attributes.builder()
                // [라벨] event.type — 이벤트 유형
                //   - 활용: event_type="conversion" 으로 필터해 전환율 계산
                .put("event.type",       eventType)

                // [라벨] flag.key — 연결된 flag 식별자
                .put("flag.key",         flagKey)

                // [라벨] flag.variant — 사용자가 평가 시 수신한 variant
                //   - 활용: on vs off 결과 비교로 실험 승자 결정
                .put("flag.variant",     flagVariant)

                // [라벨] flag.environment — 이벤트 발생 환경
                .put("flag.environment", environment)

                // [라벨] user.id — 사용자 식별자
                //   - 주의: 카디널리티 주의. 분석 시 집계 단위로 사용
                .put("user.id",          userId != null && !userId.isBlank() ? userId : "anonymous")
                .build());
    }
}
