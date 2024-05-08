package com.bazaratech.seabaas.corporate.dto.request;

import com.bazaratech.seabaas.enums.LoanActivityState;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CorporateLoanCheckerRequestDto {
    private LoanActivityState approvalStatus;
    private String approverComment;
}
