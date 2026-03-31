package com.demo.flag;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.ProviderEventDetails;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class FlagChangeListener {

    private static final Logger log = LoggerFactory.getLogger(FlagChangeListener.class);

    @Value("${flag.environment:production}")
    private String environment;

    @Value("${flag.project:flagd-devops-java}")
    private String project;

    private final UnleashApiService unleashApiService;
    private final Map<String, Boolean> cache = new ConcurrentHashMap<>();

    // [4번 lifecycle] flag별 마지막 toggle 시각 (epoch seconds)
    //   - ObservableGauge 콜백이 읽어가는 원본 데이터
    private final Map<String, Long> lastToggleTimestamp = new ConcurrentHashMap<>();

    // GC 수거 방지용 강한 참조 — 필드로 보관하지 않으면 콜백이 실행되지 않음
    @SuppressWarnings("FieldCanBeLocal")
    private final io.opentelemetry.api.metrics.ObservableLongGauge lastToggleGauge;

    public FlagChangeListener(UnleashApiService unleashApiService, OpenTelemetrySdk openTelemetrySdk) {
        this.unleashApiService = unleashApiService;

        // [4번 lifecycle] last.toggle.timestamp Gauge
        //   - 타입: ObservableLongGauge (폴링 시점마다 콜백이 현재 맵 값을 제공)
        //   - 의미: flag가 마지막으로 toggle된 Unix epoch 초
        //   - Prometheus 노출 이름: feature_flag_last_toggle_timestamp_seconds
        //   - 활용: now() - last_toggle 로 경과 시간 계산 → 장기 미변경 flag 탐지
        this.lastToggleGauge = openTelemetrySdk.getMeter("feature-flag-demo")
                .gaugeBuilder("last.toggle.timestamp")
                .ofLongs()
                .setDescription("Unix epoch seconds of the last toggle event per flag")
                .setUnit("s")
                .buildWithCallback(measurement ->
                        lastToggleTimestamp.forEach((flagKey, epochSeconds) ->
                                measurement.record(epochSeconds, Attributes.of(
                                        AttributeKey.stringKey("flag.key"),         flagKey,
                                        AttributeKey.stringKey("flag.environment"), environment
                                ))
                        )
                );
    }

    // OpenFeatureBeans에서 provider 등록 후 호출
    public void onConfigurationChanged(ProviderEventDetails details) {
        List<String> changed = details.getFlagsChanged();
        if (changed == null || changed.isEmpty()) return;

        Client client = OpenFeatureAPI.getInstance().getClient();
        String timestamp = Instant.now().toString();

        for (String flagKey : changed) {
            Boolean prev = cache.get(flagKey);
            Boolean curr = client.getBooleanValue(flagKey, false);

            FlagChangeEventType eventType = resolveEventType(prev, curr);

            // [1번 tag] Unleash Admin API에서 flag에 붙은 tag 목록 조회
            //   - 활용: 릴리즈·도메인 단위로 변경 이벤트를 묶어서 분석
            //   - admin-token 미설정 시 빈 리스트 반환 (graceful fallback)
            List<String> tags = unleashApiService.getTagsForFlag(flagKey);

            emitLog(flagKey, prev, curr, eventType, timestamp, tags);
            cache.put(flagKey, curr);
            // [4번 lifecycle] 마지막 toggle 시각 갱신
            lastToggleTimestamp.put(flagKey, Instant.now().getEpochSecond());
        }
    }

    public void updateCache(String flagKey, Boolean value) {
        Boolean prev = cache.put(flagKey, value);
        // prev == null 은 첫 평가(초기화)이므로 toggle로 보지 않음
        if (prev != null && !prev.equals(value)) {
            lastToggleTimestamp.put(flagKey, Instant.now().getEpochSecond());
            log.info("[FlagChangeListener] toggle detected via evaluation: flag={} {} → {}", flagKey, prev, value);
        }
    }

    private FlagChangeEventType resolveEventType(Boolean prev, Boolean curr) {
        if (prev == null)   return FlagChangeEventType.UNKNOWN;
        if (!prev && curr)  return FlagChangeEventType.ENABLED;
        if (prev && !curr)  return FlagChangeEventType.DISABLED;
        return FlagChangeEventType.UNKNOWN;
    }

    private void emitLog(String flagKey, Boolean prev, Boolean curr,
                         FlagChangeEventType eventType, String timestamp,
                         List<String> tags) {
        String prevStr  = prev != null ? prev.toString() : "unknown";
        String diff     = prevStr + " → " + curr;
        String tagsStr  = tags.isEmpty() ? "none" : String.join(",", tags);

        log.atInfo()
                .addKeyValue("event",       "flag.change")
                .addKeyValue("flag.key",    flagKey)
                .addKeyValue("event.type",  eventType.name())
                .addKeyValue("environment", environment)
                .addKeyValue("project",     project)
                .addKeyValue("timestamp",   timestamp)
                .addKeyValue("pre.value",   prevStr)
                .addKeyValue("post.value",  String.valueOf(curr))
                .addKeyValue("diff",        diff)
                // [1번 tag] flag에 붙은 tag 목록 (Unleash Admin API에서 조회)
                //   - 활용: "release-v2" tag가 붙은 flag 변경 이벤트만 필터링
                .addKeyValue("tags",        tagsStr)
                .log("[FlagChangeListener] flag.change: flag={} type={} diff={} tags={}",
                        flagKey, eventType.name(), diff, tagsStr);
    }
}
