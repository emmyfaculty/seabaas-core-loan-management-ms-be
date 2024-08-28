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
    private Boolean Status;
    private UUID CurrentlyRunningEoCId;
    private UUID CycleId;
    private String BranchCode;
    private String BranchName;

}
