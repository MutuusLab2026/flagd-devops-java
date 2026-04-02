package com.demo.flag;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class UnleashApiServiceTest {

    @Mock
    private RestClient restClient;

    // RestClient.RequestHeadersUriSpec<S>의 제네릭을 raw type으로 처리
    @SuppressWarnings("rawtypes")
    @Mock
    private RestClient.RequestHeadersUriSpec uriSpec;

    @Mock
    private RestClient.ResponseSpec responseSpec;

    private UnleashApiService unleashApiService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MockitoAnnotations.openMocks(this);
        unleashApiService = new UnleashApiService("http://unleash:4242/api", "admin-token");
        ReflectionTestUtils.setField(unleashApiService, "restClient", restClient);

        // RestClient 체인을 단계별로 분리하여 stubbing
        // (Object[]) any() 캐스팅으로 uri(String,Map) / uri(String,Function) 오버로드와의 컴파일 모호성 제거
        when(restClient.get()).thenReturn(uriSpec);
        when(uriSpec.uri(anyString(), (Object[]) any())).thenReturn(uriSpec);
        when(uriSpec.retrieve()).thenReturn(responseSpec);
    }

    // API 호출 성공 시 flag에 연결된 tag 값 목록을 반환한다
    @Test
    void getTagsForFlag_success() {
        UnleashFeatureResponse response = new UnleashFeatureResponse();
        UnleashFeatureResponse.Tag tag = new UnleashFeatureResponse.Tag();
        tag.setValue("release-v2");
        response.setTags(List.of(tag));
        when(responseSpec.body(UnleashFeatureResponse.class)).thenReturn(response);

        List<String> tags = unleashApiService.getTagsForFlag("my-feature");

        assertThat(tags).containsExactly("release-v2");
    }

    // API 호출 실패(예외 발생) 시 빈 리스트를 반환한다
    @Test
    void getTagsForFlag_fail() {
        when(responseSpec.body(UnleashFeatureResponse.class))
                .thenThrow(new RuntimeException("Unauthorized"));

        List<String> tags = unleashApiService.getTagsForFlag("my-feature");

        assertThat(tags).isEmpty();
    }
}
