package co.peerless.seabaas.services.model;

import co.peerless.seabaas.dto.request.EODLogDataDto;
import co.peerless.seabaas.model.lms.EODPenaltyRecordModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
public class PenaltyAccrualResult {
    EODLogDataDto eodLogDataDto;
    LoanRepaymentScheduleModel loanRepaymentScheduleModel;
    EODPenaltyRecordModel eodPenaltyRecordModel;
    BigDecimal penaltyAccrualAmount;

}
