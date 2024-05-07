package com.bazaratech.seabaas.corporate.dto.request;

import com.bazaratech.seabaas.enums.LoanActivityState;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoanCheckerRequestDto {
    private PermissionDto permission;
    private LoanActivityState approvalStatus;
    private String approverComment;
    private String branch;
}
