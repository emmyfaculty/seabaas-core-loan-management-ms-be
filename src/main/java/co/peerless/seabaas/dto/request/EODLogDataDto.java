package co.peerless.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@ToString
public class EODLogDataDto implements Serializable {
    private String eocRunId;
    private String eocRunName;
    private String sortCode;
    private String stageId;
    private String stageName;
    private String activityId;
    private String activityName;
    private String module;
    private String branchCode;
    private String branchName;
    private List<String> impactedDatabaseTables;
    private String logLevel;
    private String logMessage;
    private List<Object> logObjects;
    private String activityStatus;
    private LocalDateTime timeStamp;
    @JsonIgnore //Do not remove it will break EOC...
    private LocalDate coreBankingDate;

    @JsonIgnore //Do not remove it will break EOC...
    private LocalDate cobDate;

    private boolean hasActivityRunEnded;
    private boolean hasStageRunEnded;
    private boolean hasEocRunEnded;
    private int totalNumberOfStages;
    private int totalNumberOfActivities;
    private int totalSuccessful;
    private int totalFailed;
    private int totalCount;
    @JsonProperty("isRetry")
    private boolean isRetry;

}
