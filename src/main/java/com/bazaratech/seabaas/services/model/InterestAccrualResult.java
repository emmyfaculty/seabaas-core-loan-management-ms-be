package com.bazaratech.seabaas.services.model;

import com.bazaratech.seabaas.dto.request.EODLogDataDto;
import com.bazaratech.seabaas.model.EODAccrualRecordModel;
import com.bazaratech.seabaas.model.EODPenaltyRecordModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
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
