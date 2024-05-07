package com.bazaratech.seabaas.corporate.dto.response;

import com.bazaratech.seabaas.corporate.dto.CorporateLoanDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;
import java.util.UUID;

@Getter
@Setter
public class CorporateLoanResponseBodyDto {
    private UUID loanId;
    private String loanAccount;
    private LoanActivityState loanStatus;
    private CorporateLoanDto loan;
    private String productName;
    private Timestamp updatedOn;
    private UUID reviewedById;
}
