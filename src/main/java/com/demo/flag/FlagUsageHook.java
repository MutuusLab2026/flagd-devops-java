package com.demo.flag;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.Hook;
import dev.openfeature.sdk.HookContext;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.LongHistogram;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * OpenFeature 전역 Hook.
 *
 * 모든 Boolean flag 평가가 끝날 때마다 {@code evaluation.count} 카운터와
 * {@code evaluation.latency} 히스토그램을 기록한다.
 */
@Component
public class FlagUsageHook implements Hook<Boolean> {

    private static final Logger log = LoggerFactory.getLogger(FlagUsageHook.class);

    // [3번 latency] before/after 사이 경과 시간을 스레드 안전하게 전달
    private static final ThreadLocal<Long> startTimeNs = new ThreadLocal<>();

    private final LongCounter   evaluationCounter;
    private final LongHistogram latencyHistogram;
    private final FlagChangeListener flagChangeListener;

    // [2번 environment] FLAG_ENVIRONMENT 환경변수에서 주입
    private final String environment;

    // [3번 app version] APP_VERSION 환경변수에서 주입
    private final String appVersion;

    public FlagUsageHook(
            OpenTelemetrySdk openTelemetrySdk,
            FlagChangeListener flagChangeListener,
            @Value("${flag.environment:production}") String environment,
            @Value("${app.version:unknown}") String appVersion
    ) {
        this.flagChangeListener = flagChangeListener;
        this.environment        = environment;
        this.appVersion         = appVersion;

        var meter = openTelemetrySdk.getMeter("feature-flag-demo");

        // [지표] evaluation.count
        //   - 타입: Counter (단조 증가, 재시작 시 0으로 초기화)
        //   - 의미: flag 평가가 일어날 때마다 1씩 누적되는 총 호출 횟수
        //   - Prometheus 노출 이름: feature_flag_evaluation_count_total
        //   - 활용: rate(…[1m]) 으로 초당 평가 요청 수, increase(…[5m]) 으로 구간 내 총 호출 수 파악
        this.evaluationCounter = meter
                .counterBuilder("evaluation.count")
                .setDescription("Feature flag evaluation count by flag key and variant")
                .setUnit("1")
                .build();

        // [3번 latency] evaluation.latency
        //   - 타입: Histogram (분포 측정)
        //   - 의미: flag 평가 1회에 걸린 시간 (ms)
        //   - Prometheus 노출 이름: feature_flag_evaluation_latency_*
        //   - 활용: 특정 flag·환경에서 평가 지연 집중 여부 감지, SLO 설계
        this.latencyHistogram = meter
                .histogramBuilder("evaluation.latency")
                .ofLongs()
                .setDescription("Flag evaluation latency in milliseconds")
                .setUnit("ms")
                .build();

        log.info("[FlagUsageHook] OTel counter/histogram initialized");
    }

    // [3번 latency] 평가 시작 시각 기록
    @Override
    public Optional<EvaluationContext> before(HookContext<Boolean> ctx, Map<String, Object> hints) {
        startTimeNs.set(System.nanoTime());
        return Optional.empty();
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

        // [3번 reason] 평가 결과 상세 사유
        //   - 활용: FALLBACK·DEFAULT 급증 시 Unleash 연결 이상 또는 rule 설정 오류 의심
        String reason = Optional.ofNullable(details.getReason())
                .filter(r -> !r.isBlank())
                .orElse("UNKNOWN");

        // [2번 userId / 3번 user.key] EvaluationContext의 targeting key에서 사용자 식별자 추출
        //   - 주의: 유니크한 userId마다 새 시계열이 생성되어 고카디널리티 문제 발생 가능
        //           프로덕션에서는 userId 대신 세그먼트·그룹 단위 사용 권장
        String userId = Optional.ofNullable(ctx.getCtx())
                .map(EvaluationContext::getTargetingKey)
                .filter(k -> k != null && !k.isBlank())
                .orElse("anonymous");

        log.debug("[FlagUsageHook] flag={} variant={} reason={} user={}",
                ctx.getFlagKey(), variant, reason, userId);

        // Attributes.of()는 최대 6쌍 제한 → 7개 이상은 builder() 사용
        Attributes attrs = Attributes.builder()
                // [지표] flag.key — 평가된 flag 식별자
                //   - 활용: sum by(flag_key) 로 flag별 호출 빈도 비교
                .put("flag.key",         ctx.getFlagKey())

                // [지표] flag.variant — 반환된 variant 이름 (on/off)
                //   - 활용: on/off 분포 비율로 롤아웃 진행률 모니터링
                .put("flag.variant",     variant)

                // [지표] flag.value — boolean 결과값 문자열
                //   - 활용: variant와 value 불일치 케이스 감지
                .put("flag.value",       String.valueOf(details.getValue()))

                // [3번 reason] flag.reason — 평가 결과 상세 사유
                //   - 예: TARGETING_MATCH, DEFAULT, DISABLED, FALLBACK, UNKNOWN
                .put("flag.reason",      reason)

                // [2번 environment] flag.environment — 평가가 발생한 환경
                //   - FLAG_ENVIRONMENT 환경변수에서 주입 (prod/dev 구분)
                //   - 활용: prod vs dev 트래픽 비교, 환경별 rollout 상태 점검
                .put("flag.environment", environment)

                // [3번 app version] app.version — 애플리케이션 버전
                //   - APP_VERSION 환경변수에서 주입
                //   - 활용: SDK 업그레이드 전후 평가 패턴 비교
                .put("app.version",      appVersion)

                // [2번 userId / 3번 user.key] user.id — 평가 요청 사용자 식별자
                //   - EvaluationContext targetingKey에서 추출
                .put("user.id",          userId)
                .build();

        evaluationCounter.add(1, attrs);

        // [3번 latency] 평가 지연 시간 기록
        recordLatency(ctx.getFlagKey(), variant, false);

        flagChangeListener.updateCache(ctx.getFlagKey(), details.getValue());
    }

    /** flag 평가 실패 시에도 에러 카운트와 latency를 기록한다. */
    @Override
    public void error(HookContext<Boolean> ctx,
                      Exception error,
                      Map<String, Object> hints) {

        log.warn("[FlagUsageHook] flag={} evaluation error: {}", ctx.getFlagKey(), error.getMessage());

        // Attributes.of()는 최대 6쌍 제한 → 7개 이상은 builder() 사용
        evaluationCounter.add(1, Attributes.builder()
                // [라벨] flag.key — 에러가 발생한 flag 식별자
                .put("flag.key",         ctx.getFlagKey())

                // [라벨] flag.variant = "error"
                //   - Unleash 연결 실패, 타임아웃, flag 미정의 등 평가 자체가 불가능한 경우
                //   - 활용: flag_variant="error" 건수를 알림 조건으로 설정 → Unleash 장애 감지
                .put("flag.variant",     "error")

                // [라벨] flag.value = "error"
                .put("flag.value",       "error")

                // [3번 reason] 에러 사유
                .put("flag.reason",      "ERROR")

                // [2번 environment] 에러 발생 환경
                .put("flag.environment", environment)

                // [3번 app version]
                .put("app.version",      appVersion)

                .put("user.id",          "anonymous")
                .build());

        // [3번 latency] 에러 케이스도 latency 기록
        recordLatency(ctx.getFlagKey(), "error", true);
    }

    /** before()에서 기록한 시작 시각과 현재 시각의 차이를 Histogram에 기록한다. */
    private void recordLatency(String flagKey, String variant, boolean isError) {
        Long start = startTimeNs.get();
        startTimeNs.remove();

        if (start == null) return;

        long latencyMs = (System.nanoTime() - start) / 1_000_000;

        latencyHistogram.record(latencyMs, Attributes.of(
                AttributeKey.stringKey("flag.key"),         flagKey,
                AttributeKey.stringKey("flag.variant"),     variant,
                AttributeKey.stringKey("flag.environment"), environment,
                AttributeKey.booleanKey("error"),           isError
        ));
    }
}
