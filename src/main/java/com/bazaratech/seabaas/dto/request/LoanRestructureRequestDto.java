package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.LoanDto;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanRestructureRequestDto implements Serializable {
    private UUID loanId;
    private BigDecimal outstandingBalance;
    private BigDecimal newPrincipal;
    private LoanDto loan;
    private List<UUID> collateral;
}
