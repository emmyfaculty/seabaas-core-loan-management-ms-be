package com.bazaratech.seabaas.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
public class LoanSuggestionDto {
    private String productName;
    private UUID loanId;
}
