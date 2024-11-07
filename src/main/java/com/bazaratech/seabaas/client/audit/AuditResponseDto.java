package com.bazaratech.seabaas.client.audit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AuditResponseDto {
    private String responseCode;
    private String responseMessage;
}
