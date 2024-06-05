package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanActivityState;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class LoanCheckerRequestDto {
    @NotBlank(message = "approval status cannot be null or empty")
    private LoanActivityState approvalStatus;
    @NotNull(message = "loan request id cannot be null")
    private UUID requestId;
    private String approverComment;
}
