package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EmailNotificationRequestDto {

    private String medium;
    private String recipient;
    private String templateCode;
    private String subject;
    private String service;
    @JsonProperty("data")
    private Map<String, Object> data;
    @JsonProperty("meta")
    private Meta meta;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Meta {

        private List<String> recipients;
        private Sender sender;

        @Builder
        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class Sender {
            private String email;
            private String name;
        }
    }

    @Override
    public String toString() {
        return "EmailNotificationRequestDto{" +
                "medium='" + medium + '\'' +
                ", recipient='" + recipient + '\'' +
                ", templateCode='" + templateCode + '\'' +
                ", subject='" + subject + '\'' +
                ", service='" + service + '\'' +
                ", data=" + data +
                ", meta=" + meta +
                '}';
    }
}
