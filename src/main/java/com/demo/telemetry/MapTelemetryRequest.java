package com.demo.telemetry;

/**
 * 프론트엔드에서 5초마다 전송하는 지도 좌표 요청 DTO.
 */
public class MapTelemetryRequest {

    private double lng;
    private double lat;
    private double zoom;

    public MapTelemetryRequest() {}

    public MapTelemetryRequest(double lng, double lat, double zoom) {
        this.lng  = lng;
        this.lat  = lat;
        this.zoom = zoom;
    }

    public double getLng()  { return lng; }
    public double getLat()  { return lat; }
    public double getZoom() { return zoom; }

    public void setLng(double lng)   { this.lng = lng; }
    public void setLat(double lat)   { this.lat = lat; }
    public void setZoom(double zoom) { this.zoom = zoom; }
}
