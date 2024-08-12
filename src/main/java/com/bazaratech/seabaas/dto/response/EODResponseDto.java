package com.bazaratech.seabaas.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class EODResponseDto {
    private long accuralCount;
    private long repaymentCount;
    private long overdraftCount;
    private String message;    
}
