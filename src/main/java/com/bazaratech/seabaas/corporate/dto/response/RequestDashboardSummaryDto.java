package com.bazaratech.seabaas.corporate.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestDashboardSummaryDto {

    private long all;
    private long approved;
    //This also means pending
    private long inReview;
    //This also means rejected
    private long inIssue;
    private long draft;
}
