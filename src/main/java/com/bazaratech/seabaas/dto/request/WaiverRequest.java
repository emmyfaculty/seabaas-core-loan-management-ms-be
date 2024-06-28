package com.bazaratech.seabaas.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

@Getter
@Setter
@ToString
public class WaiverRequest {

    private BigDecimal newPrincipal;
    private Integer newTenor;
    private BigDecimal newInterestRate;
    @Size(max = 500, message = "Reason cannot contain more than 300 characters")
    private String reason;
    private String supportingDocsBase64;
}