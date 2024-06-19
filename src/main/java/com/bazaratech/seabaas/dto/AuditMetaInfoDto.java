package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AuditMetaInfoDto {
  private String debitAccountLedgers;
  private String creditAccountLedgers;
  private String loanEntryInformation;
  private String loanProduct;
  private String loanAmount;
}
