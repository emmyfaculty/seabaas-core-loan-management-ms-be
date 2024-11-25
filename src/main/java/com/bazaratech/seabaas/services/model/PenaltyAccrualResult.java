package com.bazaratech.seabaas.services.model;

import lombok.*;

import java.math.BigDecimal;

import com.bazaratech.seabaas.model.lms.EODPenaltyRecordModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;

@Getter
@Setter
@Builder
public class PenaltyAccrualResult {
    LoanRepaymentScheduleModel loanRepaymentScheduleModel;
    EODPenaltyRecordModel eodPenaltyRecordModel;
    BigDecimal penaltyAccrualAmount;

}
