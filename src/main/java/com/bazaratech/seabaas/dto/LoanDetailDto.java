package com.bazaratech.seabaas.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import java.util.UUID;

@Setter
@Getter
@Builder
public class LoanDetailDto {

    private UUID id;
    private boolean isRequest;
    private String reviewedBy;
    private String createdBy;
    private UUID createdById;
    private String reviewerBranch;
    private String initiatorBranch;
    private Boolean isDisbursementToOtherAccount;
    private String otherCustomerAccount;
    private String loanContractAccount;
    private String disbursementAcct;
    private boolean isTranchEnabled;
    private String loanProductName;
    private String loanAccount;
    private boolean isApplyDefaultProductFees;
    private String primaryAccount;
}
