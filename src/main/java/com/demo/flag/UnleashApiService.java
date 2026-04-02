package com.demo.flag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Unleash Admin API 클라이언트.
 *
 * FlagChangeListener에서 flag 변경 이벤트 로그에 tag 정보를 포함하기 위해 사용한다.
 * Admin API는 client token이 아닌 admin token이 필요하므로 별도 설정이 필요하다.
 */
@Service
public class UnleashApiService {

    private static final Logger log = LoggerFactory.getLogger(UnleashApiService.class);

    private final RestClient restClient;

    public UnleashApiService(
            @Value("${unleash.server-url}") String serverUrl,
            @Value("${unleash.admin-token:}") String adminToken
    ) {
        this.restClient = RestClient.builder()
                .baseUrl(serverUrl)  // http://unleash:4242/api
                .defaultHeader("Authorization", adminToken)
                .build();
    }

    /**
     * flag에 붙은 tag 값 목록을 반환한다.
     * Admin token 미설정 또는 API 오류 시 빈 리스트 반환.
     */
    public List<String> getTagsForFlag(String flagKey) {
        try {
            UnleashFeatureResponse response = restClient.get()
                    .uri("/admin/features/{name}", flagKey)
                    .retrieve()
                    .body(UnleashFeatureResponse.class);

            return Optional.ofNullable(response)
                    .stream()
                    .flatMap(r -> r.getTags().stream())
                    .map(UnleashFeatureResponse.Tag::getValue)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.debug("[UnleashApiService] tag 조회 실패 — flag={}: {}", flagKey, e.getMessage());
            return List.of();
        }
    }
}
