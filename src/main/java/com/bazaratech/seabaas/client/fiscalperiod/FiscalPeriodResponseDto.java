package com.bazaratech.seabaas.client.fiscalperiod;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FiscalPeriodResponseDto {
    private boolean success;
    private FiscalPeriodResponseData data;


    @Getter
    @Setter
    public class FiscalPeriodResponseData {
        private String start_date;
        private String end_date;
        private String fiscal_period_code;
        private int holiday_count;
        private int weekend_count;
        private int business_day_count;
        private int total_days;
    }
}

//{
//        "success": true,
//        "data": {
//        "start_date": "2025-08-28",
//        "end_date": "2026-09-28",
//        "fiscal_period_code": "FY-2025",
//        "holiday_count": 0,
//        "weekend_count": 114,
//        "business_day_count": 283,
//        "total_days": 397
//        }
//        }

