package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.response.LoanContractResponseBodyDto;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.List;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanContractResponseBodyWrapperDto {

    private BigDecimal globalLimit;
    private BigDecimal outstandingBalance;
    private BigDecimal totalApprovedAmount;
    private List<LoanContractResponseBodyDto> loanContracts;
}


