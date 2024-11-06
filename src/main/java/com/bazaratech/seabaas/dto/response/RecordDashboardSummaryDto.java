package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecordDashboardSummaryDto {

    private long all;
    private long approved;
    //This also means pending
    private long performing;
    //This also means rejected
    private long nonPerforming;
    private long closed;
    private long overdraft;
}
