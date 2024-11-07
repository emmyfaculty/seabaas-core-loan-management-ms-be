package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanActivityState;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class ApplicationStageCountDto {
    private LoanActivityState applicationStage;
    private long count;
}
