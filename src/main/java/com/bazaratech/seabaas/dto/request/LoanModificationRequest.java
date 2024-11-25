package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.model.lms.LoanAssetModel;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.List;

@Getter
@Setter
@ToString
public class LoanModificationRequest {
    @NotNull(message = "loan Object cannot be null")
    @Valid
    private LoanDto loan;
    private List<LoanAssetModel> collateral;
    private WaiverRequest waiverRequest;
}
