package com.demo.telemetry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Nominatim OpenStreetMap Reverse Geocoding 클라이언트.
 *
 * <p>Rate limit: 1 req/s (무료 정책).
 * 프론트엔드 폴링이 5초 간격이므로 단일 사용자 기준 안전.
 *
 * <p>Nominatim ToS: User-Agent 헤더 필수.
 */
@Service
public class NominatimService {

    private static final Logger log = LoggerFactory.getLogger(NominatimService.class);

    private final RestClient restClient;

    public NominatimService(
            @Value("${nominatim.base-url}") String baseUrl,
            @Value("${nominatim.user-agent}") String userAgent
    ) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("User-Agent", userAgent)
                .defaultHeader("Accept-Language", "en")
                .build();
    }

    /**
     * 위경도를 주소 정보로 역지오코딩한다.
     * API 오류 시 null 반환 (호출부에서 graceful fallback 처리).
     */
    public NominatimResponse reverseGeocode(double lat, double lng) {
        try {
            return restClient.get()
                    .uri("/reverse?format=jsonv2&lat={lat}&lon={lon}", lat, lng)
                    .retrieve()
                    .body(NominatimResponse.class);
        } catch (Exception e) {
            log.warn("Nominatim API 호출 실패 — lat={} lng={}: {}", lat, lng, e.getMessage());
            return null;
        }
    }
}
