package com.bazaratech.seabaas.dto.request;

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
public class EODRunTriggerDto {

    private String eocRunId;
    private String eocRunName;
    private String stageId;
    private String stageName;
    private String module;
    private String branchCode;
    private String branchName;
    private Integer totalNumberOfStages;
    private Integer totalNumberOfActivities;
}
