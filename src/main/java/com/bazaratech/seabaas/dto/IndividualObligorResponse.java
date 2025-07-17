package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.math.BigDecimal;
@Data
public class IndividualObligorResponse {
    private boolean status;
    private int responseCode;
    private ResponseData responseData;

    @Data
    public static class ResponseData {
        private String customerId;
        private String justification;
        @JsonProperty("individualObligorLimit")
        private BigDecimal individualObligorLimit;
    }
}
