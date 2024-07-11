package com.bazaratech.seabaas.client.dms;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CollateralResponseWrapper {

    private boolean success;
    private String message;
    private Data data;

    @JsonIgnoreProperties(ignoreUnknown = true)
    @Setter
    @Getter
    public static class Data {

        @JsonProperty("_id")
        private UUID id;
        private String deletedAt;
        private boolean deleted;
        private UUID providerId;
        private String serviceName;
        private String key;
        private String documentType;
        private String fileName;
        private String uploadedBy;
        private String providerName;
        private String branchCode;
        @JsonProperty("__v")
        private int version;
        private String url;
    }
}
