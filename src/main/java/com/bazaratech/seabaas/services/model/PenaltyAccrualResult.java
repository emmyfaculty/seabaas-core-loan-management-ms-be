package com.bazaratech.seabaas.services.model;

import com.bazaratech.seabaas.model.EODPenaltyRecordModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
public class PenaltyAccrualResult {
    LoanRepaymentScheduleModel loanRepaymentScheduleModel;
    EODPenaltyRecordModel eodPenaltyRecordModel;
    BigDecimal penaltyAccrualAmount;

}
