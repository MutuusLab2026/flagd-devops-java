package com.demo.experiment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ExperimentControllerTest {

    @Mock
    private BusinessEventMetrics businessEventMetrics;

    private ExperimentController controller;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        controller = new ExperimentController(businessEventMetrics);
    }

    // ──────────────────────────────────────────────
    // recordEvent()
    // ──────────────────────────────────────────────

    // 유효한 요청 시 메트릭을 기록하고 200 OK를 반환한다
    @Test
    void recordEvent_success() {
        BusinessEventRequest req = buildRequest("conversion", "navigation-3d", "on", "user-42");

        ResponseEntity<Void> result = controller.recordEvent(req);

        assertThat(result.getStatusCode().value()).isEqualTo(200);
        verify(businessEventMetrics).record("conversion", "navigation-3d", "on", "user-42");
    }

    // eventType이 null이면 메트릭 기록 없이 400을 반환한다
    @Test
    void recordEvent_fail_nullEventType() {
        BusinessEventRequest req = buildRequest(null, "navigation-3d", "on", "user-42");

        ResponseEntity<Void> result = controller.recordEvent(req);

        assertThat(result.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(businessEventMetrics);
    }

    // eventType이 공백이면 메트릭 기록 없이 400을 반환한다
    @Test
    void recordEvent_fail_blankEventType() {
        BusinessEventRequest req = buildRequest("   ", "navigation-3d", "on", "user-42");

        ResponseEntity<Void> result = controller.recordEvent(req);

        assertThat(result.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(businessEventMetrics);
    }

    // flagKey가 null이면 메트릭 기록 없이 400을 반환한다
    @Test
    void recordEvent_fail_nullFlagKey() {
        BusinessEventRequest req = buildRequest("conversion", null, "on", "user-42");

        ResponseEntity<Void> result = controller.recordEvent(req);

        assertThat(result.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(businessEventMetrics);
    }

    // flagKey가 공백이면 메트릭 기록 없이 400을 반환한다
    @Test
    void recordEvent_fail_blankFlagKey() {
        BusinessEventRequest req = buildRequest("conversion", "   ", "on", "user-42");

        ResponseEntity<Void> result = controller.recordEvent(req);

        assertThat(result.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(businessEventMetrics);
    }

    // flagVariant가 null이면 "unknown"으로 대체하고 200 OK를 반환한다
    @Test
    void recordEvent_fail_nullFlagVariant() {
        BusinessEventRequest req = buildRequest("conversion", "navigation-3d", null, "user-42");

        ResponseEntity<Void> result = controller.recordEvent(req);

        assertThat(result.getStatusCode().value()).isEqualTo(200);
        verify(businessEventMetrics).record("conversion", "navigation-3d", "unknown", "user-42");
    }

    // flagVariant가 공백이면 "unknown"으로 대체하고 200 OK를 반환한다
    @Test
    void recordEvent_fail_blankFlagVariant() {
        BusinessEventRequest req = buildRequest("conversion", "navigation-3d", "   ", "user-42");

        ResponseEntity<Void> result = controller.recordEvent(req);

        assertThat(result.getStatusCode().value()).isEqualTo(200);
        verify(businessEventMetrics).record("conversion", "navigation-3d", "unknown", "user-42");
    }

    // ──────────────────────────────────────────────
    // 헬퍼
    // ──────────────────────────────────────────────
    private BusinessEventRequest buildRequest(String eventType, String flagKey,
                                              String flagVariant, String userId) {
        BusinessEventRequest req = new BusinessEventRequest();
        req.setEventType(eventType);
        req.setFlagKey(flagKey);
        req.setFlagVariant(flagVariant);
        req.setUserId(userId);
        return req;
    }
}
