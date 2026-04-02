package com.demo.telemetry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class NominatimServiceTest {

    @Mock
    private RestClient restClient;

    // RestClient.RequestHeadersUriSpec<S>의 제네릭을 raw type으로 처리
    @SuppressWarnings("rawtypes")
    @Mock
    private RestClient.RequestHeadersUriSpec uriSpec;

    @Mock
    private RestClient.ResponseSpec responseSpec;

    private NominatimService nominatimService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MockitoAnnotations.openMocks(this);
        nominatimService = new NominatimService("http://test.nominatim.org", "test-agent");
        ReflectionTestUtils.setField(nominatimService, "restClient", restClient);

        // RestClient 체인을 단계별로 분리하여 stubbing
        // uri(String, Object...) 의 varargs 원소(lat, lng) 각각에 any() 지정
        when(restClient.get()).thenReturn(uriSpec);
        when(uriSpec.uri(anyString(), any(), any())).thenReturn(uriSpec);
        when(uriSpec.retrieve()).thenReturn(responseSpec);
    }

    // API 호출 성공 시 NominatimResponse 객체를 반환한다
    @Test
    void reverseGeocode_success() {
        NominatimResponse expected = new NominatimResponse();
        expected.setDisplayName("Seoul, South Korea");
        when(responseSpec.body(NominatimResponse.class)).thenReturn(expected);

        NominatimResponse result = nominatimService.reverseGeocode(37.5665, 126.9780);

        assertThat(result).isNotNull();
        assertThat(result.getDisplayName()).isEqualTo("Seoul, South Korea");
    }

    // API 호출 실패(예외 발생) 시 null을 반환한다
    @Test
    void reverseGeocode_fail() {
        when(responseSpec.body(NominatimResponse.class))
                .thenThrow(new RuntimeException("Connection refused"));

        NominatimResponse result = nominatimService.reverseGeocode(0.0, 0.0);

        assertThat(result).isNull();
    }
}
