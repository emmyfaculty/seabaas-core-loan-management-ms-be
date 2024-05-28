package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanRequestReview;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

@Getter
@Setter
@ToString
public class LoanLiquidationReviewDto {
    @NotNull(message = "loan liquidation id cannot be null")
    private UUID loanLiquidationId;
    @NotBlank(message = "review status cannot be null or empty")
    private LoanRequestReview reviewStatus;
}
