package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.util.UUID;

@Getter
@Setter
public class TranchCheckerRequestDto {
    @NotNull(message = "approval status cannot be null")
    private LoanStatus tranchStatus;
    @NotNull(message = "tranchRequestId cannot be null")
    private UUID tranchRequestId;
    private String approverComment;
}
