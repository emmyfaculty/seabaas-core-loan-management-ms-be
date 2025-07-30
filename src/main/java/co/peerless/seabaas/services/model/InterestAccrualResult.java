package co.peerless.seabaas.services.model;

import co.peerless.seabaas.dto.request.EODLogDataDto;
import co.peerless.seabaas.model.lms.EODAccrualRecordModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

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
