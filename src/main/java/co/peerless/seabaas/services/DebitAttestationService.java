package co.peerless.seabaas.services;

import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.util.CommonUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service for debit attestation - queries repayment schedules due on the current business date
 * for loans with DISBURSED status and sends email notifications.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DebitAttestationService {

    private final CamsService camsService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final LoanRepository loanRepository;
    private final EmailNotificationService emailNotificationService;

    @Value("${job.schedules.debit-attestation.business-date-days-offset:1}")
    private int businessDateDaysOffset;

    /**
     * Gets repayment schedules where lm_due_date equals business date + 1
     * for loans with status DISBURSED.
     *
     * @return list of repayment schedules due on business date + 1 for disbursed loans
     */
    public List<LoanRepaymentScheduleModel> getSchedulesDueOnBusinessDateForDisbursedLoans() {
        LocalDate businessDate = CommonUtil.businessDate(camsService);
        LocalDate dueDate = businessDate.plusDays(businessDateDaysOffset);
        return loanRepaymentScheduleRepository.findSchedulesDueOnBusinessDateForDisbursedLoans(dueDate);
    }

    /**
     * Runs debit attestation: fetches schedules due on business date + 1 for disbursed loans,
     * groups by loan, and sends attestation email notification for each.
     */
    public int runDebitAttestationAndSendNotifications() {
        LocalDate businessDate = CommonUtil.businessDate(camsService);
        LocalDate dueDate = businessDate.plusDays(businessDateDaysOffset);
        List<LoanRepaymentScheduleModel> schedules =
                loanRepaymentScheduleRepository.findSchedulesDueOnBusinessDateForDisbursedLoans(dueDate);

        if (schedules.isEmpty()) {
            log.info("DebitAttestationService | No schedules due on {}, skipping", dueDate);
            return 0;
        }

        Map<UUID, List<LoanRepaymentScheduleModel>> schedulesByLoanId = schedules.stream()
                .collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId));

        int sentCount = 0;
        for (Map.Entry<UUID, List<LoanRepaymentScheduleModel>> entry : schedulesByLoanId.entrySet()) {
            UUID loanId = entry.getKey();
            List<LoanRepaymentScheduleModel> loanSchedules = entry.getValue();

            Optional<LoanModel> loanOpt = loanRepository.findByLoanId(loanId);
            if (loanOpt.isEmpty()) {
                log.warn("DebitAttestationService | Loan not found for loanId={}, skipping attestation", loanId);
                continue;
            }

            try {
                emailNotificationService.sendDebitAttestationNotification(loanOpt.get(), loanSchedules, dueDate);
                sentCount++;
            } catch (Exception e) {
                log.error("DebitAttestationService | Error sending attestation for loanId={}: {}", loanId, e.getMessage(), e);
            }
        }

        return sentCount;
    }
}
