package com.demo.uiconfig;

public class UiConfigResponse {

    private String navigationMode;
    private String themeMode;
    private String mapStyle;
    private int pitch;
    private int bearing;
    private String mapboxToken;

    public UiConfigResponse(String navigationMode, String themeMode, String mapStyle, int pitch, int bearing, String mapboxToken) {
        this.navigationMode = navigationMode;
        this.themeMode = themeMode;
        this.mapStyle = mapStyle;
        this.pitch = pitch;
        this.bearing = bearing;
        this.mapboxToken = mapboxToken;
    }

    public String getNavigationMode() {
        return navigationMode;
    }

    public String getThemeMode() {
        return themeMode;
    }

    public String getMapStyle() {
        return mapStyle;
    }

    public int getPitch() {
        return pitch;
    }

    public int getBearing() {
        return bearing;
    }

    public String getMapboxToken() {
        return mapboxToken;
    }
}