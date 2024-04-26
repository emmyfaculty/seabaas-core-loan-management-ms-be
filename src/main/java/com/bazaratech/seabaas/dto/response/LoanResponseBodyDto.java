package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import lombok.Getter;
import lombok.Setter;

import java.sql.Timestamp;
import java.util.UUID;

@Getter
@Setter
public class LoanResponseBodyDto {
    private UUID loanId;
    private String loanAccount;
    private LoanActivityState loanStatus;
    private LoanDto loan;
    private String productName;
    private Timestamp updatedOn;
    private UUID reviewedById;
}
