package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.LoanDraftDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.model.lms.AdditionalFacilityDetailsModel;
import com.bazaratech.seabaas.model.lms.LoanAssetModel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class RequestBodyWrapperDraftDto {
    private LoanDraftDto loan;
    private List<LoanAssetModel> collaterals;
    private AdditionalFacilityDetailsModel additionalFacilityDetails;
}
