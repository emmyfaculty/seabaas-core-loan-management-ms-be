package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.TranchStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.util.UUID;

@Getter
@Setter
public class TranchCheckerRequestDto {
    @NotNull(message = "approval status cannot be null")
    private TranchStatus tranchStatus;
    @NotNull(message = "loan id cannot be null")
    private UUID loanId;
    @NotNull(message = "tranch id cannot be null")
    private UUID tranchId;
    private String approverComment;
}
