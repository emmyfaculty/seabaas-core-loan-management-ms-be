package com.bazaratech.seabaas.QATest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductArrayResponse {
    private boolean status;
    private int responseCode;
    private String responseMessage;
    @JsonProperty("responseData")
    private Products responseData;
}
