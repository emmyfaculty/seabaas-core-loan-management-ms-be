package com.bazaratech.seabaas.corporate.dto.request;

import com.bazaratech.seabaas.corporate.dto.CorporateLoanDto;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CorporateRequestBodyWrapper {
    private CorporateLoanDto loan;
    private List<UUID> collateral;
}
