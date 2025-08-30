package co.peerless.seabaas.dto;

import co.peerless.seabaas.enums.LoanActivityState;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class ApplicationStageCountDto {
    private LoanActivityState applicationStage;
    //private PerfomanceConfigurationEnum performanceClassification;
    private long count;
}
