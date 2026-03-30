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
                .getMeter("feature-flag-demo")
                .counterBuilder("feature_flag.evaluation.count")
                .setDescription("Feature flag evaluation count by flag key and variant")
                .setUnit("1")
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
                AttributeKey.stringKey("flag.key"),     ctx.getFlagKey(),
                AttributeKey.stringKey("flag.variant"), variant,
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
                AttributeKey.stringKey("flag.key"),     ctx.getFlagKey(),
                AttributeKey.stringKey("flag.variant"), "error",
                AttributeKey.stringKey("flag.value"),   "error"
        ));
    }
}
