package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanRequestReview;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

@Getter
@Setter
@ToString
public class LoanLiquidationReviewDto {
    @NotNull(message = "loan request id cannot be null")
    private UUID loanRequestId;
    @NotNull(message = "approval status cannot be null")
    private LoanRequestReview approvalStatus;
}
