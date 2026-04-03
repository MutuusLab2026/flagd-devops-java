package com.demo.experiment;

import io.opentelemetry.sdk.OpenTelemetrySdk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BusinessEventMetricsTest {

    private BusinessEventMetrics businessEventMetrics;

    @BeforeEach
    void setUp() {
        // 외부 연결이 없는 No-Op SDK 사용
        OpenTelemetrySdk sdk = OpenTelemetrySdk.builder().build();
        businessEventMetrics = new BusinessEventMetrics(sdk, "test");
    }

    // ──────────────────────────────────────────────
    // record()
    // ──────────────────────────────────────────────

    // 유효한 userId가 있을 때 카운터를 정상 기록한다
    @Test
    void record_success() {
        businessEventMetrics.record("conversion", "navigation-3d", "on", "user-42");
        // 예외 없이 완료 + OTel No-Op counter에 정상 기록
    }

    // userId가 null이면 "anonymous"로 대체하고 카운터를 기록한다
    @Test
    void record_fail_nullUserId() {
        businessEventMetrics.record("click", "welcome-message", "off", null);
        // userId == null → "anonymous" 폴백, 예외 없이 완료
    }

    // userId가 공백이면 "anonymous"로 대체하고 카운터를 기록한다
    @Test
    void record_fail_blankUserId() {
        businessEventMetrics.record("view", "night-mode", "on", "   ");
        // userId.isBlank() → "anonymous" 폴백, 예외 없이 완료
    }
}
