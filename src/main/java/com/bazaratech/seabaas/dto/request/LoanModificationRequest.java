package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.model.LoanAssetModel;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@ToString
public class LoanModificationRequest {
    @NotNull(message = "loan Object cannot be null")
    private LoanDto loan;
    private List<LoanAssetModel> collateral;
    private WaiverRequest waiverRequest;
}
