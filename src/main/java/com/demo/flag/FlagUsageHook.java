package com.demo.flag;

import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.Hook;
import dev.openfeature.sdk.HookContext;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * OpenFeature 전역 Hook.
 *
 * 모든 Boolean flag 평가가 끝날 때마다 {@code feature_flag.evaluation.count} 카운터를
 * 1씩 증가시킨다. OtelConfig 가 생성한 {@link OpenTelemetrySdk} Bean 을 직접 주입받아
 * No-Op 반환 문제를 방지한다.
 */
@Component
public class FlagUsageHook implements Hook<Boolean> {

    private static final Logger log = LoggerFactory.getLogger(FlagUsageHook.class);

    private final LongCounter evaluationCounter;
    private final FlagChangeListener flagChangeListener;

    public FlagUsageHook(OpenTelemetrySdk openTelemetrySdk, FlagChangeListener flagChangeListener) {
        this.flagChangeListener = flagChangeListener;
        this.evaluationCounter = openTelemetrySdk
                .getMeter("feature-flag-demo")  // 이 Hook이 속한 계측 라이브러리(Meter)의 논리적 이름
                // [지표] evaluation.count
                //   - 타입: Counter (단조 증가, 재시작 시 0으로 초기화)
                //   - 의미: flag 평가가 일어날 때마다 1씩 누적되는 총 호출 횟수
                //   - Prometheus 노출 이름: feature_flag_evaluation_count_total
                //     (OTel Collector namespace "feature_flag" + OTel 원본 이름 + Prometheus _total 접미사)
                //   - 활용: rate(…[1m]) 으로 초당 평가 요청 수, increase(…[5m]) 으로 구간 내 총 호출 수 파악
                .counterBuilder("evaluation.count")
                .setDescription("Feature flag evaluation count by flag key and variant")
                .setUnit("1")  // 단위 없음(횟수)
                .build();

        log.info("[FlagUsageHook] OTel counter initialized: feature_flag.evaluation.count");
    }

    /**
     * flag 평가 성공 후 호출된다.
     * variant 가 없으면 value(true/false) 를 "on"/"off" 로 매핑한다.
     */
    @Override
    public void after(HookContext<Boolean> ctx,
                      FlagEvaluationDetails<Boolean> details,
                      Map<String, Object> hints) {

        String variant = (details.getVariant() != null)
                ? details.getVariant()
                : (Boolean.TRUE.equals(details.getValue()) ? "on" : "off");

        log.debug("[FlagUsageHook] flag={} variant={} value={}",
                ctx.getFlagKey(), variant, details.getValue());

        evaluationCounter.add(1, Attributes.of(
                // [라벨] flag.key
                //   - 평가된 flag의 식별자 (예: "navigation-3d", "night-mode", "welcome-message")
                //   - 활용: sum by(flag_key) 로 flag별 호출 빈도 비교
                AttributeKey.stringKey("flag.key"),     ctx.getFlagKey(),

                // [라벨] flag.variant
                //   - Unleash가 반환한 variant 이름 (예: "on", "off")
                //   - variant가 null이면 boolean 결과값을 "on"/"off"로 변환하여 사용
                //   - 활용: sum by(flag_variant) 로 on/off 분포 비율 확인 → 점진적 롤아웃 진행률 모니터링
                AttributeKey.stringKey("flag.variant"), variant,

                // [라벨] flag.value
                //   - 평가 결과의 boolean 문자열 표현 ("true" 또는 "false")
                //   - flag.variant와 거의 동일 정보지만, variant가 커스텀 이름일 때 실제 반환값을 확인하는 용도
                //   - 활용: flag.variant="on"이지만 flag.value="false"인 케이스가 있다면 설정 불일치 감지
                AttributeKey.stringKey("flag.value"),   String.valueOf(details.getValue())
        ));

        flagChangeListener.updateCache(ctx.getFlagKey(), details.getValue());
    }

    /** flag 평가 실패 시에도 에러 카운트를 기록한다. */
    @Override
    public void error(HookContext<Boolean> ctx,
                      Exception error,
                      Map<String, Object> hints) {

        log.warn("[FlagUsageHook] flag={} evaluation error: {}", ctx.getFlagKey(), error.getMessage());

        evaluationCounter.add(1, Attributes.of(
                // [라벨] flag.key — 에러가 발생한 flag 식별자
                AttributeKey.stringKey("flag.key"),     ctx.getFlagKey(),

                // [라벨] flag.variant = "error"
                //   - Unleash 연결 실패, 타임아웃, flag 미정의 등 평가 자체가 불가능한 경우
                //   - 활용: flag_variant="error" 건수를 알림 조건으로 설정 → Unleash 장애 감지
                AttributeKey.stringKey("flag.variant"), "error",

                // [라벨] flag.value = "error"
                //   - 에러 상황이므로 실제 반환값 없음을 명시
                AttributeKey.stringKey("flag.value"),   "error"
        ));
    }
}
