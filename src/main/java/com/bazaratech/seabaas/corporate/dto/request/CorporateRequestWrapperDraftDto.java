package com.bazaratech.seabaas.corporate.dto.request;

import com.bazaratech.seabaas.corporate.dto.CorporateLoanDraftDto;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CorporateRequestWrapperDraftDto {
    private CorporateLoanDraftDto loan;
    private List<UUID> collateral;
}
