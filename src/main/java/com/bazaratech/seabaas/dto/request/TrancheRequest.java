package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class TrancheRequest {

    @NotNull(message = "Loan Id cannot be null")
    private UUID loanId;
    private Boolean isRequest;
    @NotNull(message = "Loan Product Name cannot be null")
    private String loanProductName;
    @NotNull(message = "Loan Product Category cannot be null")
    private String loanProductCategory;
    private String loanPurpose;

    @NotNull(message = "Approved Principal Amount cannot be null")
    private String approvedPrincipal;
    private String firstTrancheAmount;
    @NotNull(message = "Outstanding balance cannot be null")
    private BigDecimal outstandingBalance;

    @NotNull(message = "New Tranche Amount cannot be null")
    private BigDecimal newTrancheAmount;

    @NotNull(message = "New Tranche Tenor cannot be null")
    private LoanTenorPeriod newTrancheTenor;
    @NotNull(message = "New Tranche Tenor value cannot be null")
    private Integer newTrancheValue;
}
