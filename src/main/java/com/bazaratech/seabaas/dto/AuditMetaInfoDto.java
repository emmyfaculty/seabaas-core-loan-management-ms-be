package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuditMetaInfoDto {
  private String debitAccountLedgers;
  private String creditAccountLedgers;
  private String loanEntryInformation;
  private String loanProductName;
  private String loanAmount;
  private String accountNumber;
  private String customerName;
  private LocalDate loanMaturityDate;
  private BigDecimal interestRate;
  private Integer tenorValue;
  private LoanTenorPeriod tenorPeriod;
  private LocalDate DisbursementDate;
}
