package com.bazaratech.seabaas.client.audit;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AuditResponseDto {
    private String responseCode;
    private String responseMessage;
}
