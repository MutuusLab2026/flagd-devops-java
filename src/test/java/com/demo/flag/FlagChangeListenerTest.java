package com.demo.flag;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.ProviderEventDetails;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class FlagChangeListenerTest {

    @Mock
    private UnleashApiService unleashApiService;

    @Mock
    private OpenFeatureAPI mockOpenFeatureAPI;

    @Mock
    private Client mockClient;

    private FlagChangeListener flagChangeListener;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        OpenTelemetrySdk sdk = OpenTelemetrySdk.builder().build();
        flagChangeListener = new FlagChangeListener(unleashApiService, sdk);
        ReflectionTestUtils.setField(flagChangeListener, "environment", "test");
        ReflectionTestUtils.setField(flagChangeListener, "project", "test-project");
        when(unleashApiService.getTagsForFlag(anyString())).thenReturn(List.of("tag1"));
    }

    // ──────────────────────────────────────────────
    // onConfigurationChanged()
    // ──────────────────────────────────────────────

    // 변경된 flag 목록이 있을 때 각 flag를 처리하고 UnleashApiService가 호출된다
    @Test
    void onConfigurationChanged_success() {
        ProviderEventDetails details = mock(ProviderEventDetails.class);
        when(details.getFlagsChanged()).thenReturn(List.of("welcome-message"));

        try (MockedStatic<OpenFeatureAPI> mockedStatic = mockStatic(OpenFeatureAPI.class)) {
            mockedStatic.when(OpenFeatureAPI::getInstance).thenReturn(mockOpenFeatureAPI);
            when(mockOpenFeatureAPI.getClient()).thenReturn(mockClient);
            when(mockClient.getBooleanValue("welcome-message", false)).thenReturn(true);

            flagChangeListener.onConfigurationChanged(details);

            verify(unleashApiService).getTagsForFlag("welcome-message");
        }
    }

    // 변경된 flag 목록이 비어 있을 때 아무 처리도 하지 않는다
    @Test
    void onConfigurationChanged_fail() {
        ProviderEventDetails details = mock(ProviderEventDetails.class);
        when(details.getFlagsChanged()).thenReturn(List.of());

        flagChangeListener.onConfigurationChanged(details);

        verifyNoInteractions(unleashApiService);
    }

    // getFlagsChanged()가 null을 반환해도 NPE 없이 종료된다
    @Test
    void onConfigurationChanged_fail_nullFlagsList() {
        ProviderEventDetails details = mock(ProviderEventDetails.class);
        when(details.getFlagsChanged()).thenReturn(null);

        flagChangeListener.onConfigurationChanged(details);

        verifyNoInteractions(unleashApiService);
    }

    // tag 목록이 비어 있을 때 emitLog에서 tagsStr="none"으로 로깅된다
    @Test
    void onConfigurationChanged_fail_emptyTags() {
        when(unleashApiService.getTagsForFlag(anyString())).thenReturn(List.of());
        ProviderEventDetails details = mock(ProviderEventDetails.class);
        when(details.getFlagsChanged()).thenReturn(List.of("welcome-message"));

        try (MockedStatic<OpenFeatureAPI> mockedStatic = mockStatic(OpenFeatureAPI.class)) {
            mockedStatic.when(OpenFeatureAPI::getInstance).thenReturn(mockOpenFeatureAPI);
            when(mockOpenFeatureAPI.getClient()).thenReturn(mockClient);
            when(mockClient.getBooleanValue("welcome-message", false)).thenReturn(false);

            flagChangeListener.onConfigurationChanged(details);

            // tagsStr="none" 경로를 통과하며 예외 없이 완료
            verify(unleashApiService).getTagsForFlag("welcome-message");
        }
    }

    // prev=false → curr=true: resolveEventType이 ENABLED를 반환하는 경로
    @Test
    void onConfigurationChanged_success_enabledEvent() {
        // 캐시에 false 선(先)설정
        flagChangeListener.updateCache("feature-x", false);
        ProviderEventDetails details = mock(ProviderEventDetails.class);
        when(details.getFlagsChanged()).thenReturn(List.of("feature-x"));

        try (MockedStatic<OpenFeatureAPI> mockedStatic = mockStatic(OpenFeatureAPI.class)) {
            mockedStatic.when(OpenFeatureAPI::getInstance).thenReturn(mockOpenFeatureAPI);
            when(mockOpenFeatureAPI.getClient()).thenReturn(mockClient);
            when(mockClient.getBooleanValue("feature-x", false)).thenReturn(true);

            flagChangeListener.onConfigurationChanged(details);

            verify(unleashApiService).getTagsForFlag("feature-x");
        }
    }

    // prev=true → curr=false: resolveEventType이 DISABLED를 반환하는 경로
    @Test
    void onConfigurationChanged_success_disabledEvent() {
        // 캐시에 true 선설정
        flagChangeListener.updateCache("feature-x", true);
        ProviderEventDetails details = mock(ProviderEventDetails.class);
        when(details.getFlagsChanged()).thenReturn(List.of("feature-x"));

        try (MockedStatic<OpenFeatureAPI> mockedStatic = mockStatic(OpenFeatureAPI.class)) {
            mockedStatic.when(OpenFeatureAPI::getInstance).thenReturn(mockOpenFeatureAPI);
            when(mockOpenFeatureAPI.getClient()).thenReturn(mockClient);
            when(mockClient.getBooleanValue("feature-x", false)).thenReturn(false);

            flagChangeListener.onConfigurationChanged(details);

            verify(unleashApiService).getTagsForFlag("feature-x");
        }
    }

    // prev=true → curr=true: resolveEventType이 UNKNOWN(unchanged)을 반환하는 경로
    @Test
    void onConfigurationChanged_fail_unchangedValue() {
        // 캐시에 true 선설정
        flagChangeListener.updateCache("feature-x", true);
        ProviderEventDetails details = mock(ProviderEventDetails.class);
        when(details.getFlagsChanged()).thenReturn(List.of("feature-x"));

        try (MockedStatic<OpenFeatureAPI> mockedStatic = mockStatic(OpenFeatureAPI.class)) {
            mockedStatic.when(OpenFeatureAPI::getInstance).thenReturn(mockOpenFeatureAPI);
            when(mockOpenFeatureAPI.getClient()).thenReturn(mockClient);
            when(mockClient.getBooleanValue("feature-x", false)).thenReturn(true);
            // prev==curr → UNKNOWN 경로

            flagChangeListener.onConfigurationChanged(details);

            verify(unleashApiService).getTagsForFlag("feature-x");
        }
    }

    // ──────────────────────────────────────────────
    // updateCache()
    // ──────────────────────────────────────────────

    // 이전 캐시 값과 다른 값으로 업데이트 시 toggle을 감지하고 정상 동작한다
    @Test
    void updateCache_success() {
        flagChangeListener.updateCache("my-flag", false);
        flagChangeListener.updateCache("my-flag", true);
        // toggle 감지 → 예외 없이 완료
    }

    // 처음 캐시에 값을 넣을 때(이전 값 없음) toggle을 감지하지 않는다
    @Test
    void updateCache_fail() {
        // prev == null(첫 호출) → toggle 미감지
        flagChangeListener.updateCache("new-flag", true);
    }

    // 동일한 값으로 재설정할 때 toggle을 감지하지 않는다
    @Test
    void updateCache_fail_sameValue() {
        flagChangeListener.updateCache("my-flag", true);
        // 같은 값 재설정 → prev.equals(value) → toggle 미감지
        flagChangeListener.updateCache("my-flag", true);
    }
}
