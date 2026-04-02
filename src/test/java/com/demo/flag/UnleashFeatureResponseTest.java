package com.demo.flag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UnleashFeatureResponseTest {

    // tags가 설정된 경우 tag 값 목록을 정상적으로 반환한다
    @Test
    void getTags_success() {
        UnleashFeatureResponse response = new UnleashFeatureResponse();
        UnleashFeatureResponse.Tag tag = new UnleashFeatureResponse.Tag();
        tag.setType("simple");
        tag.setValue("release-v2");
        response.setTags(List.of(tag));

        assertThat(response.getTags()).hasSize(1);
        assertThat(response.getTags().get(0).getValue()).isEqualTo("release-v2");
        assertThat(response.getTags().get(0).getType()).isEqualTo("simple");
    }

    // tags가 null인 경우 빈 리스트를 반환한다(NPE 방지)
    @Test
    void getTags_fail() {
        UnleashFeatureResponse response = new UnleashFeatureResponse();
        // tags 미설정(null 상태)

        assertThat(response.getTags()).isEmpty();
    }
}
