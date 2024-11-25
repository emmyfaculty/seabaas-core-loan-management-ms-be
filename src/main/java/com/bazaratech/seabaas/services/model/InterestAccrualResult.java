package com.bazaratech.seabaas.services.model;

import com.bazaratech.seabaas.dto.request.EODLogDataDto;
import com.bazaratech.seabaas.model.lms.EODAccrualRecordModel;
import com.bazaratech.seabaas.model.lms.EODPenaltyRecordModel;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
public class InterestAccrualResult {
    EODLogDataDto eodLogDataDto;
    LoanRepaymentScheduleModel loanRepaymentScheduleModel;
    EODAccrualRecordModel eodAccrualRecordModel;
    BigDecimal interestAccrualAmount;
    LoanModel loan;
}
