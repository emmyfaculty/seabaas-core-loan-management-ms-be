package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;


public class ResponseStatusDto {
    private String statusDesc;
    private String statusCode;
    public ResponseStatusDto(String statusCode, String statusDesc){
        this.statusCode = statusCode;
        this.statusDesc = statusDesc;
    }
}
