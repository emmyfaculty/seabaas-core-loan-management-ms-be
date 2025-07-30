package co.peerless.seabaas.dto;

import co.peerless.seabaas.enums.PerfomanceConfigurationEnum;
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
