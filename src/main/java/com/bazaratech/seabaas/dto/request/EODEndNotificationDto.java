package com.bazaratech.seabaas.dto.request;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.Getter;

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
