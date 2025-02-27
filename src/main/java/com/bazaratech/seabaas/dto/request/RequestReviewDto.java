package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanRequestReview;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.UUID;

@Getter
@Setter
@ToString
public class RequestReviewDto {
    @NotNull(message = "loan request id cannot be null")
    private UUID requestId;
    @NotNull(message = "approval status cannot be null")
    private LoanRequestReview approvalStatus;
    private String approverComment;

    @JsonIgnore
    private Boolean isOverdraw = false;
}
