package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class AuditMetaInfoDto {
  private String debitAccountLedgers;
  private String creditAccountLedgers;
  private String loanEntryInformation;
  private String loanProductName;
  private String loanAmount;
  private String accountNumber;
  private String customerName;
  private LocalDate loanMaturityDate;
}
