package com.bazaratech.seabaas.corporate.dto.response;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class EODResponseDto {
    private String status;
    private String message;
    private String loanId; 
    private Boolean isDue;


  
    
}
