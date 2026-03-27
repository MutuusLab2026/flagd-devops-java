package com.demo.uiconfig;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UiConfigController {

    private final OpenFeatureAPI openFeatureAPI;

    @Value("${mapbox.access-token}")
    private String mapboxToken;

    @Autowired
    public UiConfigController(OpenFeatureAPI openFeatureAPI) {
        this.openFeatureAPI = openFeatureAPI;
    }

    @GetMapping("/ui-config")
    public UiConfigResponse getUiConfig() {
        Client client = openFeatureAPI.getClient();

        boolean is3DNavigation = client.getBooleanValue("navigation-3d", false);
        boolean isNightMode = client.getBooleanValue("night-mode", false);

        return new UiConfigResponse(
                is3DNavigation ? "3D" : "2D",
                isNightMode ? "NIGHT" : "DAY",
                isNightMode
                        ? "mapbox://styles/mapbox/dark-v11"
                        : "mapbox://styles/mapbox/light-v11",
                is3DNavigation ? 60 : 0,
                is3DNavigation ? -17 : 0,
                mapboxToken
        );
    }
}