package com.bazaratech.seabaas.services.model;

import com.bazaratech.seabaas.dto.request.EODLogDataDto;
import lombok.*;

import java.math.BigDecimal;

import com.bazaratech.seabaas.model.lms.EODPenaltyRecordModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;

@Getter
@Setter
@Builder
public class PenaltyAccrualResult {
    EODLogDataDto eodLogDataDto;
    LoanRepaymentScheduleModel loanRepaymentScheduleModel;
    EODPenaltyRecordModel eodPenaltyRecordModel;
    BigDecimal penaltyAccrualAmount;

}
