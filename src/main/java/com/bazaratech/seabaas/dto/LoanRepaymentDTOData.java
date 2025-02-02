package com.bazaratech.seabaas.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Setter
@Getter
@AllArgsConstructor
public class LoanRepaymentDTOData {
    private String loanAccount;
    private UUID loanId;
    private  BigDecimal interestRate;
    private String currency;
    private UUID rescheduleId;
    private Timestamp dueDate;
}
