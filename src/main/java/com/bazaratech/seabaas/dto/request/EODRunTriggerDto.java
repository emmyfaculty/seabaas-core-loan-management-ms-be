package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class EODRunTriggerDto {

    private String cycleId;
    private String eocRunId;
    private String stageId;
    private String eocRunName;
    private String stageName;
    private String activityName;
    private String activityId;
    private String branchCode;
    private String branchName;
    private Integer totalNumberOfStages;
    private Integer totalNumberOfActivities;
    private String lastActivityInStage;
    private String lastStage;
    private String activityStage;
    private String module;
    private String impactedDatabaseTables;
    private String sortCode;
    private String page;
    private String loanId;
    @JsonProperty("isRetry")
    private boolean isRetry;
    @JsonFormat(shape = JsonFormat.Shape.ARRAY, pattern = "yyyy-MM-dd")
    private LocalDate coreBankingDate;

    @JsonFormat(shape = JsonFormat.Shape.ARRAY, pattern = "yyyy-MM-dd")
    private LocalDate cobDate;
}
