package com.bazaratech.seabaas.batch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import java.time.LocalDateTime;

/**
 * Scheduler responsible for triggering the loan repayment email notification job at scheduled intervals.
 * <p>
 * This class uses Spring's {@link EnableScheduling} annotation to schedule tasks based on cron expressions.
 * It triggers the loan repayment email notification job using the configured cron expression defined in
 * the application properties. The job sends out email reminders for loan repayments.
 * </p>
 **/
 @Configuration
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class EmailNotificationScheduler {

    private final JobLauncher jobLauncher;
    private final EmailRepaymentNotificationConfig loanRepaymentScheduleReminder;
    private final String CLASS_NAME = "EmailNotificationScheduler";

    @Scheduled(cron = "${job.schedules.loan-repayment-email-notification-cron}")
    public void init() throws Exception {
        log.info("{} | init() | triggering job to send email notifications for loan repayments  | startTime : {}", CLASS_NAME, LocalDateTime.now());
        JobParameters jobParameters = new JobParametersBuilder()
                .addLong("time", System.currentTimeMillis())
                .toJobParameters();
        jobLauncher.run(loanRepaymentScheduleReminder.innitiateEmailNotificationForLoanRepaymentUpdates_Job(), jobParameters);
        log.info("{}} | init() | endTime : {}", CLASS_NAME, LocalDateTime.now());
    }
}
