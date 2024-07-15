package com.bazaratech.seabaas.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class EODResponseDto {
    private int accuralCount;
    private int repaymentCount;
    private String message;    
}
