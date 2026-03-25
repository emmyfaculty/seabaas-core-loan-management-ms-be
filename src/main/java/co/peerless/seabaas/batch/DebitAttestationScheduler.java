package co.peerless.seabaas.batch;

import co.peerless.seabaas.services.DebitAttestationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDateTime;

/**
 * Scheduler responsible for running debit attestation at scheduled intervals.
 * <p>
 * Runs daily at 6:00 AM to perform debit attestation.
 * Queries lm_loan where status is DISBURSED and lm_loan_repayment_schedule where
 * lm_due_date equals the current business date. Loops through results and sends
 * attestation email notification for each loan.
 * Uses ShedLock to ensure only one instance processes the job at a time in a multi-instance environment.
 * </p>
 */
@Configuration
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class DebitAttestationScheduler {

    private static final String CLASS_NAME = "DebitAttestationScheduler";

    private final DebitAttestationService debitAttestationService;

    @Value("${job.schedules.debit-attestation.enabled:true}")
    private boolean enabled;

    /**
     * Scheduled job that runs daily at 6:00 AM for debit attestation.
     */
    @Scheduled(cron = "${job.schedules.debit-attestation-cron}")
    @SchedulerLock(
            name = "DebitAttestationScheduler_runDebitAttestation",
            lockAtMostFor = "${job.schedules.debit-attestation.lock-at-most-for:PT30M}",
            lockAtLeastFor = "${job.schedules.debit-attestation.lock-at-least-for:5m}"
    )
    public void runDebitAttestation() {
        if (!enabled) {
            log.debug("{} | runDebitAttestation() | Job is disabled, skipping execution", CLASS_NAME);
            return;
        }

        log.info("{} | runDebitAttestation() | Starting debit attestation job | startTime: {}",
                CLASS_NAME, LocalDateTime.now());

        try {
            int sentCount = debitAttestationService.runDebitAttestationAndSendNotifications();

            log.info("{} | runDebitAttestation() | Sent {} debit attestation email(s) | endTime: {}",
                    CLASS_NAME, sentCount, LocalDateTime.now());
        } catch (Exception e) {
            log.error("{} | runDebitAttestation() | Error: {} | endTime: {}", CLASS_NAME, e.getMessage(), LocalDateTime.now(), e);
        }
    }
}
