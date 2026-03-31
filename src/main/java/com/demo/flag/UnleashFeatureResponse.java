package com.demo.flag;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Unleash Admin API /api/admin/features/{name} 응답 DTO.
 * flag에 붙은 tag 목록을 읽기 위해 사용한다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class UnleashFeatureResponse {

    private List<Tag> tags;

    public List<Tag> getTags() { return tags != null ? tags : List.of(); }
    public void setTags(List<Tag> tags) { this.tags = tags; }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Tag {
        private String type;
        private String value;

        public String getType()  { return type; }
        public String getValue() { return value; }
        public void setType(String type)   { this.type = type; }
        public void setValue(String value) { this.value = value; }
    }
}
