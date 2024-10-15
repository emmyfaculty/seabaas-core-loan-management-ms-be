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

@Configuration
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class SchedulerConfig {

    private final JobLauncher jobLauncher;
    private final EmailRemindersLoanRepaymentDueConfig loanRepaymentScheduleReminder;

    @Scheduled(cron = "0 */20 * * * ?")
    public void init() throws Exception {
        log.info("SchedulerConfig | init() | triggering job to send email notifications for loan repayments  | startTime : {}", LocalDateTime.now());
        JobParameters jobParameters = new JobParametersBuilder()
                .addLong("time", System.currentTimeMillis())
                .toJobParameters();
        jobLauncher.run(loanRepaymentScheduleReminder.innitiateEmailNotificationForLoanRepaymentUpdates_Job(), jobParameters);
        log.info("SchedulerConfig | init() | endTime : {}", LocalDateTime.now());
    }
}
