package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.model.AdditionalFacilityDetailsModel;
import com.bazaratech.seabaas.model.LoanAssetModel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class RequestBodyWrapperDto {
    //private PermissionDto permission;
    //@Valid
    private LoanDto loan;
    private List<LoanAssetModel> collaterals;
    @Valid
    private List<ChargeRequestDto> charges;
    private AdditionalFacilityDetailsModel additionalFacilityDetails;
}
