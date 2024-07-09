package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.model.LoanAssetModel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanRestructureRequestDto implements Serializable {
    @NotNull(message = "loan Id cannot be null")
    private UUID loanId;
    @NotNull(message = "outstanding balance cannot be null")
    @DecimalMin(value = "1.00", message = "outstanding balance be at least 1.00")
    private BigDecimal outstandingBalance;
    @NotNull(message = "new Principal cannot be null")
    @DecimalMin(value = "1.00", message = "new principal be at least 1.00")
    private BigDecimal newPrincipal;
    private LoanDto loan;
    private List<LoanAssetModel> collaterals;
}
