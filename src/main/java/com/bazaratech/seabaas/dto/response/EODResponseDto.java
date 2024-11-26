package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class EODResponseDto {
    private long accrualCount;
    private long repaymentCount;
    private long overdraftCount;

    private String message;    
}

