package com.bazaratech.seabaas.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateActivityRunStatusRequestDto {
    public String EocRunId;
    public String ActivityId;
    public String Status;
    public int TotalVolumesToBeProcessed;
    public int TotalVolumesProcessed;
    public int TotalVolumesFailed;
    public int TotalVolumesSkipped;
    public int TotalVolumePassed;
}
