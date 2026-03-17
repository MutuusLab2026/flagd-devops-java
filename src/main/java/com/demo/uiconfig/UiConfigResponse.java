package com.demo.uiconfig;

public class UiConfigResponse {

    private String navigationMode;
    private String themeMode;
    private String mapStyle;
    private int pitch;
    private int bearing;

    public UiConfigResponse(String navigationMode, String themeMode, String mapStyle, int pitch, int bearing) {
        this.navigationMode = navigationMode;
        this.themeMode = themeMode;
        this.mapStyle = mapStyle;
        this.pitch = pitch;
        this.bearing = bearing;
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
}