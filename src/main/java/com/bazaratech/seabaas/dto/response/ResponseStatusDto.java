package com.bazaratech.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
public class ResponseStatusDto {
    @JsonProperty("statusCode")
    private String statusCode;

    @JsonProperty("statusDesc")
    private String statusDesc;
    public ResponseStatusDto(){

    }

    public ResponseStatusDto(String statusCode, String statusDesc){
    }
}
