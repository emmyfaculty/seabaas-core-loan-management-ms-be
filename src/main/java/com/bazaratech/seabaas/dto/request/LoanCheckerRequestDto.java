package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class LoanCheckerRequestDto {
    @NotNull(message = "approval status cannot be null")
    private LoanActivityState approvalStatus;
    @NotNull(message = "loan request id cannot be null")
    private UUID requestId;
    private String approverComment;
    @JsonIgnore
    private Boolean isOverdraw = false;
}
