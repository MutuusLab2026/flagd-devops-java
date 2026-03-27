package com.demo.telemetry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 프론트엔드로부터 5초마다 지도 좌표를 수신하고,
 * Nominatim으로 역지오코딩한 뒤 SLF4J 구조화 로그를 남긴다.
 *
 * <p>로그는 Logback → OTel Appender → OTLP HTTP → OTel Collector 순으로 전달된다.
 */
@RestController
@RequestMapping("/api")
public class MapTelemetryController {

    private static final Logger log = LoggerFactory.getLogger(MapTelemetryController.class);

    private final NominatimService nominatimService;

    public MapTelemetryController(NominatimService nominatimService) {
        this.nominatimService = nominatimService;
    }

    @PostMapping("/map-telemetry")
    public ResponseEntity<Void> receive(@RequestBody MapTelemetryRequest req) {
        double lat  = req.getLat();
        double lng  = req.getLng();
        double zoom = req.getZoom();

        String zoomLevel  = classifyZoom(zoom);
        String regionName = resolveRegionName(lat, lng, zoom);

        // log.atInfo()
        //         .addKeyValue("event",      "map_view")
        //         .addKeyValue("region",     regionName)
        //         .addKeyValue("zoom_level", zoomLevel)
        //         .addKeyValue("zoom_value", String.format("%.2f", zoom))
        //         .addKeyValue("lat",        String.format("%.6f", lat))
        //         .addKeyValue("lng",        String.format("%.6f", lng))
        //         .addKeyValue("timestamp",  ZonedDateTime.now(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")))
        //         .log("[MAP_TELEMETRY] region={} | zoom={} ({})", regionName, zoom, zoomLevel);

        return ResponseEntity.ok().build();
    }

    /**
     * zoom 값을 지리적 단위로 분류한다.
     *
     * <pre>
     *  < 6  → country     (국가)
     *  < 8  → state       (광역시/도)
     *  < 10 → city        (시/군)
     *  < 12 → district    (구/군)
     *  < 14 → neighborhood(동/읍)
     *  < 16 → street      (거리)
     *  ≥ 16 → building    (건물)
     * </pre>
     */
    private String classifyZoom(double zoom) {
        if (zoom < 6)  return "country";
        if (zoom < 8)  return "state";
        if (zoom < 10) return "city";
        if (zoom < 12) return "district";
        if (zoom < 14) return "neighborhood";
        if (zoom < 16) return "street";
        return "building";
    }

    /**
     * zoom 레벨에 맞는 지역명을 Nominatim 응답에서 추출한다.
     * API 실패 시 "unknown" 반환.
     */
    private String resolveRegionName(double lat, double lng, double zoom) {
        NominatimResponse res = nominatimService.reverseGeocode(lat, lng);
        if (res == null) return "unknown";

        NominatimResponse.Address addr = res.getAddress();
        if (addr == null) {
            return res.getDisplayName() != null ? res.getDisplayName() : "unknown";
        }

        if (zoom < 6)  return coalesce(addr.getCountry(), res.getDisplayName(), "unknown");
        if (zoom < 8)  return coalesce(addr.getState(), addr.getCountry(), "unknown");
        if (zoom < 10) return coalesce(addr.getCity(), addr.getTown(), addr.getVillage(), addr.getState(), "unknown");
        if (zoom < 12) return coalesce(addr.getCity(), addr.getTown(), addr.getVillage(), "unknown");
        if (zoom < 14) return coalesce(addr.getSuburb(), addr.getNeighbourhood(), addr.getCity(), "unknown");
        if (zoom < 16) return coalesce(addr.getRoad(), addr.getSuburb(), addr.getCity(), "unknown");

        // building 레벨: 도로명 + 건물번호
        String road = addr.getRoad();
        String num  = addr.getHouseNumber();
        if (road != null && num != null) return road + " " + num;
        return coalesce(road, addr.getSuburb(), "unknown");
    }

    /** 첫 번째로 null이 아닌 non-blank 값을 반환한다. */
    private String coalesce(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return "unknown";
    }
}
