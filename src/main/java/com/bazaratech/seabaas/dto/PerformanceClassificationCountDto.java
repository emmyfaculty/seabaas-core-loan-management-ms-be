package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.PerfomanceConfigurationEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class PerformanceClassificationCountDto {
    private PerfomanceConfigurationEnum performanceClassification;
    private long count;
}
