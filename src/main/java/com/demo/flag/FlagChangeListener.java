package com.demo.flag;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.ProviderEventDetails;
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

    private final Map<String, Boolean> cache = new ConcurrentHashMap<>();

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
            emitLog(flagKey, prev, curr, eventType, timestamp);

            cache.put(flagKey, curr);
        }
    }

    public void updateCache(String flagKey, Boolean value) {
        cache.put(flagKey, value);
    }

    private FlagChangeEventType resolveEventType(Boolean prev, Boolean curr) {
        if (prev == null)   return FlagChangeEventType.UNKNOWN;
        if (!prev && curr)  return FlagChangeEventType.ENABLED;
        if (prev && !curr)  return FlagChangeEventType.DISABLED;
        return FlagChangeEventType.UNKNOWN;
    }

    private void emitLog(String flagKey, Boolean prev, Boolean curr,
                         FlagChangeEventType eventType, String timestamp) {
        String prevStr = prev != null ? prev.toString() : "unknown";
        String diff    = prevStr + " → " + curr;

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
                .log("[FlagChangeListener] flag.change: flag={} type={} diff={}", flagKey, eventType.name(), diff);
    }
}
