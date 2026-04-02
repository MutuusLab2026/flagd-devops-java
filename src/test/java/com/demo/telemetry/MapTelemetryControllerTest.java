package com.demo.telemetry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.when;

class MapTelemetryControllerTest {

    @Mock
    private NominatimService nominatimService;

    private MapTelemetryController controller;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        controller = new MapTelemetryController(nominatimService);
    }

    // ──────────────────────────────────────────────
    // receive() 기본 성공/실패
    // ──────────────────────────────────────────────

    // Nominatim이 유효한 주소를 반환할 때 예외 없이 200 OK를 응답한다
    @Test
    void receive_success() {
        NominatimResponse.Address address = new NominatimResponse.Address();
        address.setCity("Seoul");
        NominatimResponse response = new NominatimResponse();
        response.setAddress(address);
        response.setDisplayName("Seoul, South Korea");
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(response);

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(126.9780, 37.5665, 12.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // Nominatim이 null을 반환해도 NPE 없이 200 OK를 응답한다
    @Test
    void receive_fail() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(null);

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(0.0, 0.0, 5.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // ──────────────────────────────────────────────
    // classifyZoom() 미커버 브랜치 (zoom < 8, 10, 14, 16, ≥16)
    // ──────────────────────────────────────────────

    // zoom=7 → "state" 브랜치 진입
    @Test
    void receive_fail_stateZoom() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setState("Gyeonggi-do")));

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 7.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=9 → "city" 브랜치 진입
    @Test
    void receive_fail_cityZoom() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setCity("Suwon")));

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 9.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=13 → "neighborhood" 브랜치 진입
    @Test
    void receive_fail_neighborhoodZoom() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setSuburb("Gangnam-gu")));

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 13.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=15 → "street" 브랜치 진입
    @Test
    void receive_fail_streetZoom() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setRoad("Teheran-ro")));

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 15.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=17 → "building" 브랜치, road+houseNumber 조합 반환
    @Test
    void receive_fail_buildingZoom() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> {
            addr.setRoad("Teheran-ro");
            addr.setHouseNumber("152");
        }));

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 17.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // ──────────────────────────────────────────────
    // resolveRegionName() addr==null 브랜치
    // ──────────────────────────────────────────────

    // addr==null이고 displayName이 있으면 displayName을 반환한다
    @Test
    void receive_fail_nullAddress() {
        NominatimResponse response = new NominatimResponse();
        response.setDisplayName("Somewhere, Korea");
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(response);

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 12.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // addr==null이고 displayName도 null이면 "unknown"을 반환한다
    @Test
    void receive_fail_nullAddressNullDisplay() {
        NominatimResponse response = new NominatimResponse();
        // address, displayName 모두 null
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(response);

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 12.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // ──────────────────────────────────────────────
    // resolveRegionName() zoom별 coalesce 브랜치
    // ──────────────────────────────────────────────

    // zoom=4, addr.country 존재 → country 반환
    @Test
    void receive_fail_countryZoom() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setCountry("South Korea")));

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 4.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=7, state=null → country로 fallback
    @Test
    void receive_fail_stateFallback() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setCountry("South Korea")));
        // state는 null

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 7.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=9, city=null → town으로 fallback
    @Test
    void receive_fail_townFallback() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setTown("Bundang")));
        // city는 null

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 9.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=9, city/town=null → village로 fallback
    @Test
    void receive_fail_villageFallback() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setVillage("Pangyo")));
        // city, town 모두 null

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 9.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=13, suburb=null → neighbourhood로 fallback
    @Test
    void receive_fail_neighbourhoodFallback() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setNeighbourhood("Cheongdam")));
        // suburb는 null

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 13.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=17, road 있고 houseNumber=null → coalesce(road, suburb, "unknown")
    @Test
    void receive_fail_buildingNoHouseNumber() {
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(makeResponse(addr -> addr.setRoad("Teheran-ro")));
        // houseNumber는 null

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 17.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // zoom=13, 모든 주소 필드 null → "unknown" 반환
    @Test
    void receive_fail_allAddressFieldsNull() {
        NominatimResponse response = new NominatimResponse();
        response.setAddress(new NominatimResponse.Address());
        // 모든 Address 필드 null
        when(nominatimService.reverseGeocode(anyDouble(), anyDouble())).thenReturn(response);

        ResponseEntity<Void> result = controller.receive(new MapTelemetryRequest(127.0, 37.0, 13.0));

        assertThat(result.getStatusCode().value()).isEqualTo(200);
    }

    // ──────────────────────────────────────────────
    // 헬퍼: Address 설정 람다로 Response 생성
    // ──────────────────────────────────────────────
    private NominatimResponse makeResponse(java.util.function.Consumer<NominatimResponse.Address> addressConfig) {
        NominatimResponse.Address address = new NominatimResponse.Address();
        addressConfig.accept(address);
        NominatimResponse response = new NominatimResponse();
        response.setAddress(address);
        return response;
    }
}
