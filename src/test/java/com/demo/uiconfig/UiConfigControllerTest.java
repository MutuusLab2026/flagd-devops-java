package com.demo.uiconfig;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class UiConfigControllerTest {

    @Mock
    private OpenFeatureAPI openFeatureAPI;

    @Mock
    private Client client;

    private UiConfigController controller;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        controller = new UiConfigController(openFeatureAPI);
        ReflectionTestUtils.setField(controller, "mapboxToken", "test-token");
        when(openFeatureAPI.getClient()).thenReturn(client);
    }

    // navigation-3d, night-mode 플래그가 모두 활성화된 경우 3D/야간 설정을 반환한다
    @Test
    void getUiConfig_success() {
        when(client.getBooleanValue("navigation-3d", false)).thenReturn(true);
        when(client.getBooleanValue("night-mode", false)).thenReturn(true);

        UiConfigResponse response = controller.getUiConfig();

        assertThat(response.getNavigationMode()).isEqualTo("3D");
        assertThat(response.getThemeMode()).isEqualTo("NIGHT");
        assertThat(response.getMapStyle()).isEqualTo("mapbox://styles/mapbox/dark-v11");
        assertThat(response.getPitch()).isEqualTo(60);
        assertThat(response.getBearing()).isEqualTo(-17);
        assertThat(response.getMapboxToken()).isEqualTo("test-token");
    }

    // 두 플래그가 모두 비활성화된 경우 기본값(2D/주간 모드)을 반환한다
    @Test
    void getUiConfig_fail() {
        when(client.getBooleanValue("navigation-3d", false)).thenReturn(false);
        when(client.getBooleanValue("night-mode", false)).thenReturn(false);

        UiConfigResponse response = controller.getUiConfig();

        assertThat(response.getNavigationMode()).isEqualTo("2D");
        assertThat(response.getThemeMode()).isEqualTo("DAY");
        assertThat(response.getMapStyle()).isEqualTo("mapbox://styles/mapbox/light-v11");
        assertThat(response.getPitch()).isEqualTo(0);
        assertThat(response.getBearing()).isEqualTo(0);
    }
}
