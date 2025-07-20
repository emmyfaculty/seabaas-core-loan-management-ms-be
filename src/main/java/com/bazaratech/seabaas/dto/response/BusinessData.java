package com.bazaratech.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class BusinessData {

    @JsonProperty("date")
    private String date;

    @JsonProperty("next_business_day")
    private String nextBusinessDay;

    @JsonProperty("is_holiday")
    private boolean isHoliday;

    @JsonProperty("is_business_day")
    private boolean isBusinessDay;

    @JsonProperty("is_weekend")
    private boolean isWeekend;

    @JsonProperty("is_grace_period")
    private boolean isGracePeriod;

    @JsonProperty("fiscal_period_code")
    private String fiscalPeriodCode;

    @JsonProperty("is_within_current_fiscal")
    private boolean isWithinCurrentFiscal;

    @JsonProperty("week_ends")
    private String weekEnds;

    @JsonProperty("week_begins")
    private String weekBegins;

}
