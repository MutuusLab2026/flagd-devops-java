package com.demo.flag;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.HookContext;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class FlagUsageHookTest {

    @Mock
    private FlagChangeListener flagChangeListener;

    @Mock
    private HookContext<Boolean> hookContext;

    @Mock
    private EvaluationContext evaluationContext;

    @Mock
    private FlagEvaluationDetails<Boolean> evaluationDetails;

    private FlagUsageHook flagUsageHook;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        OpenTelemetrySdk sdk = OpenTelemetrySdk.builder().build();
        flagUsageHook = new FlagUsageHook(sdk, flagChangeListener, "test", "1.0.0");
    }

    // ──────────────────────────────────────────────
    // before()
    // ──────────────────────────────────────────────

    // before() 호출 시 startTime이 기록되고 빈 Optional을 반환한다
    @Test
    void before_success() {
        Optional<EvaluationContext> result = flagUsageHook.before(hookContext, Map.of());

        assertThat(result).isEmpty();
    }

    // hints가 null이어도 before()가 예외 없이 빈 Optional을 반환한다
    @Test
    void before_fail() {
        Optional<EvaluationContext> result = flagUsageHook.before(hookContext, null);

        assertThat(result).isEmpty();
    }

    // ──────────────────────────────────────────────
    // after()
    // ──────────────────────────────────────────────

    // variant가 존재할 때 after()가 메트릭을 기록하고 캐시를 업데이트한다
    @Test
    void after_success() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");
        when(hookContext.getCtx()).thenReturn(evaluationContext);
        when(evaluationContext.getTargetingKey()).thenReturn("user-123");
        when(evaluationDetails.getVariant()).thenReturn("on");
        when(evaluationDetails.getValue()).thenReturn(true);
        when(evaluationDetails.getReason()).thenReturn("TARGETING_MATCH");

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.after(hookContext, evaluationDetails, Map.of());

        verify(flagChangeListener).updateCache("welcome-message", true);
    }

    // variant가 null이고 value=false일 때 fallback variant="off"로 처리된다
    @Test
    void after_fail() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");
        when(hookContext.getCtx()).thenReturn(evaluationContext);
        when(evaluationContext.getTargetingKey()).thenReturn(null);
        when(evaluationDetails.getVariant()).thenReturn(null);
        when(evaluationDetails.getValue()).thenReturn(false);
        when(evaluationDetails.getReason()).thenReturn(null);

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.after(hookContext, evaluationDetails, Map.of());

        verify(flagChangeListener).updateCache("welcome-message", false);
    }

    // variant=null, value=true → fallback variant="on"으로 처리된다
    @Test
    void after_fail_variantNullValueTrue() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");
        when(hookContext.getCtx()).thenReturn(evaluationContext);
        when(evaluationContext.getTargetingKey()).thenReturn("user-1");
        when(evaluationDetails.getVariant()).thenReturn(null);
        when(evaluationDetails.getValue()).thenReturn(true);
        when(evaluationDetails.getReason()).thenReturn("DEFAULT");

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.after(hookContext, evaluationDetails, Map.of());

        verify(flagChangeListener).updateCache("welcome-message", true);
    }

    // ctx.getCtx()가 null이면 userId="anonymous"로 폴백된다
    @Test
    void after_fail_nullCtx() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");
        when(hookContext.getCtx()).thenReturn(null);
        when(evaluationDetails.getVariant()).thenReturn("on");
        when(evaluationDetails.getValue()).thenReturn(true);
        when(evaluationDetails.getReason()).thenReturn("TARGETING_MATCH");

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.after(hookContext, evaluationDetails, Map.of());

        verify(flagChangeListener).updateCache("welcome-message", true);
    }

    // targetingKey가 공백 문자열이면 userId="anonymous"로 폴백된다
    @Test
    void after_fail_blankTargetingKey() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");
        when(hookContext.getCtx()).thenReturn(evaluationContext);
        when(evaluationContext.getTargetingKey()).thenReturn("   "); // blank
        when(evaluationDetails.getVariant()).thenReturn("on");
        when(evaluationDetails.getValue()).thenReturn(true);
        when(evaluationDetails.getReason()).thenReturn("DEFAULT");

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.after(hookContext, evaluationDetails, Map.of());

        verify(flagChangeListener).updateCache("welcome-message", true);
    }

    // reason이 빈 문자열이면 "UNKNOWN"으로 폴백된다
    @Test
    void after_fail_blankReason() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");
        when(hookContext.getCtx()).thenReturn(evaluationContext);
        when(evaluationContext.getTargetingKey()).thenReturn("user-1");
        when(evaluationDetails.getVariant()).thenReturn("on");
        when(evaluationDetails.getValue()).thenReturn(true);
        when(evaluationDetails.getReason()).thenReturn(""); // blank → "UNKNOWN" 폴백

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.after(hookContext, evaluationDetails, Map.of());

        verify(flagChangeListener).updateCache("welcome-message", true);
    }

    // before() 없이 after()를 호출하면 recordLatency에서 start=null → 조기 반환
    @Test
    void after_fail_noBeforeCall() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");
        when(hookContext.getCtx()).thenReturn(evaluationContext);
        when(evaluationContext.getTargetingKey()).thenReturn("user-1");
        when(evaluationDetails.getVariant()).thenReturn("on");
        when(evaluationDetails.getValue()).thenReturn(true);
        when(evaluationDetails.getReason()).thenReturn("DEFAULT");

        // before() 미호출 → startTimeNs=null → recordLatency 조기 반환
        flagUsageHook.after(hookContext, evaluationDetails, Map.of());

        verify(flagChangeListener).updateCache("welcome-message", true);
    }

    // ──────────────────────────────────────────────
    // error()
    // ──────────────────────────────────────────────

    // 예외 발생 시 error()가 에러 메트릭을 기록하고 정상 완료된다
    @Test
    void error_success() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.error(hookContext, new RuntimeException("Provider error"), Map.of());

        verifyNoInteractions(flagChangeListener);
    }

    // 예외 메시지가 null이어도 error()가 NPE 없이 정상 완료된다
    @Test
    void error_fail() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");

        flagUsageHook.before(hookContext, Map.of());
        flagUsageHook.error(hookContext, new RuntimeException((String) null), Map.of());

        verifyNoInteractions(flagChangeListener);
    }

    // before() 없이 error()를 호출하면 recordLatency에서 start=null → 조기 반환
    @Test
    void error_fail_noBeforeCall() {
        when(hookContext.getFlagKey()).thenReturn("welcome-message");

        // before() 미호출 → startTimeNs=null → recordLatency 조기 반환
        flagUsageHook.error(hookContext, new RuntimeException("error"), Map.of());

        verifyNoInteractions(flagChangeListener);
    }
}
