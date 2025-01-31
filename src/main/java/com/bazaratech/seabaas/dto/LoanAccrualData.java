package com.bazaratech.seabaas.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Data
@Getter
@Setter
@AllArgsConstructor
public class LoanAccrualData {
    private String productName;
    private UUID loanId;
}
