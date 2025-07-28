package co.peerless.seabaas.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EODEndNotificationDto {

    private String ActivityRunId;
    private boolean Status;
    private String CurrentlyRunningEoCId;
    private String CycleId;
    private String BranchCode;
    private String BranchName;

}
