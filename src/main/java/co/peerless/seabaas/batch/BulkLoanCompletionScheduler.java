package co.peerless.seabaas.batch;

import co.peerless.seabaas.services.BulkLoanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDateTime;

/**
 * Scheduler responsible for processing bulk loans that have been approved but not yet completed.
 * <p>
 * This class uses Spring's {@link EnableScheduling} annotation to schedule tasks based on cron expressions.
 * It processes bulk loan requests that are in APPROVED status and updates them to their final completion status.
 * This ensures that any loans stuck in APPROVED status due to timing or processing issues are eventually completed.
 * </p>
 */
@Configuration
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class BulkLoanCompletionScheduler {

    private final BulkLoanService bulkLoanService;
    private static final String CLASS_NAME = "BulkLoanCompletionScheduler";

    @Value("${job.schedules.bulk-loan-completion.enabled:false}")
    private boolean enabled;

    /**
     * Scheduled job that runs at configured intervals to process approved bulk loans.
     * <p>
     * This job finds all bulk loan requests with APPROVED status and processes them to completion.
     * It verifies disbursement status and updates the loan request status accordingly.
     * Uses ShedLock to ensure only one instance processes the job at a time in a multi-instance environment.
     * </p>
     */
    @Scheduled(cron = "${job.schedules.bulk-loan-completion-cron}")
    @SchedulerLock(
            name = "BulkLoanCompletionScheduler_processApprovedBulkLoans",
            lockAtMostFor = "${job.schedules.bulk-loan-completion.lock-at-most-for:1h 50m}",
            lockAtLeastFor = "${job.schedules.bulk-loan-completion.lock-at-least-for:5m}"
    )
    public void processApprovedBulkLoans() {
        if (!enabled) {
            log.debug("{} | processApprovedBulkLoans() | Job is disabled, skipping execution", CLASS_NAME);
            return;
        }

        log.info("{} | processApprovedBulkLoans() | Starting bulk loan completion job | startTime: {}",
                CLASS_NAME, LocalDateTime.now());

        try {
            int processedCount = bulkLoanService.processApprovedBulkLoans();
            log.info("{} | processApprovedBulkLoans() | Successfully processed {} approved bulk loans | endTime: {}",
                    CLASS_NAME, processedCount, LocalDateTime.now());
        } catch (Exception e) {
            log.error("{} | processApprovedBulkLoans() | Error processing approved bulk loans: {} | endTime: {}",
                    CLASS_NAME, e.getMessage(), LocalDateTime.now(), e);
        }
    }
}
