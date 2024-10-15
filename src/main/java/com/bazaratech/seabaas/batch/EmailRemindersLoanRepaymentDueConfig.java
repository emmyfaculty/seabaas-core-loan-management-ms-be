package com.bazaratech.seabaas.batch;

import com.bazaratech.seabaas.batch.writers.LoanRepaymentDueIn3DaysEmailReminderSender;
import com.bazaratech.seabaas.batch.writers.LoanRepaymentDueIn5DaysEmailReminderSender;
import com.bazaratech.seabaas.batch.writers.LoanRepaymentDueIn7DaysEmailReminderSender;
import com.bazaratech.seabaas.batch.writers.PenaltyNotificationEmailSender;
import com.bazaratech.seabaas.client.auth.SystemUserAuthenticationService;
import com.bazaratech.seabaas.client.notificationTemplates.EmailNotificationSender;
import com.bazaratech.seabaas.client.user.RetrieveAllUsersByUserIdsService;
import com.bazaratech.seabaas.dto.DueLoanRepaymentDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.time.LocalDate;

@Configuration
@Slf4j
@RequiredArgsConstructor
public class EmailRemindersLoanRepaymentDueConfig {

    String LOAN_REPAYMENT_REMINDER_SQL_QUERY = "SELECT loan.lm_id as loan_id, loan.lm_relationship_officer as relationship_officer_id, loan.lm_status as status, lr.lm_payment_status as payment_status, lr.lm_id as id, lr.lm_grace_period as grace_period, " +
            "            loan.lm_customer_name as customer_name, lr.lm_due_date as due_date,  lr.lm_principal as principal, lr.lm_interest as interest, " +
            "            lr.lm_fees as fees, lr.lm_total_amount as total_amount, loan.lm_email as emails " +
            "             from lm_loan_repayment_schedule lr " +
            "                        inner join lm_loan loan on loan.lm_id = lr.lm_loan_id " +
            "                        where lm_payment_status = '%s' AND lr.lm_due_date = '%s' " +
            "             AND loan.lm_application_stage = '%s'";

    String LOAN_REPAYMENT_PENALTY_SQL_QUERY = "SELECT loan.lm_id as loan_id, loan.lm_relationship_officer as relationship_officer_id, loan.lm_status as status, lr.lm_payment_status as payment_status, lr.lm_id as id, lr.lm_grace_period as grace_period, " +
            "            loan.lm_customer_name as customer_name, lr.lm_due_date as due_date,  lr.lm_principal as principal, lr.lm_interest as interest, " +
            "            lr.lm_fees as fees, lr.lm_total_amount as total_amount, loan.lm_email as emails " +
            "             from lm_loan_repayment_schedule lr " +
            "                        inner join lm_loan loan on loan.lm_id = lr.lm_loan_id " +
            "                        where lm_payment_status IN ('PARTIALLY_PAID', 'DUE', 'LATE') AND lr.lm_grace_period = '%s' " +
            "             AND loan.lm_application_stage = '%s'";

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final EmailNotificationSender emailNotificationSender;
    private final SystemUserAuthenticationService systemUserAuthenticationService;
    private final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService;
    private final CommonUtil commonUtil;

    @Bean
    public Job innitiateEmailNotificationForLoanRepaymentUpdates_Job() {

        return new JobBuilder("initiateEmailNotificationForLoanRepaymentUpdates_Job", jobRepository)
                .preventRestart()
                .incrementer(new RunIdIncrementer())
                .start(sendRemindersForAllLoanRepaymentsDueIn3DaysStep(dataSource))
                .next(sendRemindersForAllLoanRepaymentsDueIn5DaysStep(dataSource))
                .next(sendRemindersForAllLoanRepaymentsDueIn7DaysStep(dataSource))
                .next(sendPenaltyNotificationEmailForAllPastDuePaymentsStep(dataSource))
                .build();
    }

    @Bean
    public ItemReader<DueLoanRepaymentDto> getAllLoanSchedulesDueInNext3Days(DataSource dataSource) {
        LocalDate dueDate = LocalDate.now().atStartOfDay().plusDays(3).toLocalDate();
        return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>()
                .name("getAllLoanSchedulesDueInNext3Days_Reader")
                .dataSource(dataSource)
                .sql(String.format(LOAN_REPAYMENT_REMINDER_SQL_QUERY, LoanRepaymentStatus.NOT_DUE.name(), dueDate.toString(), LoanActivityState.PERFORMING.name()))
                .rowMapper(new BeanPropertyRowMapper<>(DueLoanRepaymentDto.class))
                .build();
    }

    @Bean
    public ItemReader<DueLoanRepaymentDto> getAllLoanSchedulesDueInNext5Days(DataSource dataSource) {
        LocalDate dueDate = LocalDate.now().atStartOfDay().plusDays(5).toLocalDate();
        return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>()
                .name("getAllLoanSchedulesDueInNext5Days_Reader")
                .dataSource(dataSource)
                .sql(String.format(LOAN_REPAYMENT_REMINDER_SQL_QUERY, LoanRepaymentStatus.NOT_DUE.name(), dueDate.toString(), LoanActivityState.PERFORMING.name()))
                .rowMapper(new BeanPropertyRowMapper<>(DueLoanRepaymentDto.class))
                .build();
    }

    @Bean
    public ItemReader<DueLoanRepaymentDto> getAllUnPaidSchedulesOlderThan3Days(DataSource dataSource) {
        return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>()
                .name("getAllUnPaidSchedulesOlderThan3Days_Reader")
                .dataSource(dataSource)
                .sql(String.format(LOAN_REPAYMENT_PENALTY_SQL_QUERY, LocalDate.now().atStartOfDay().minusDays(3).toLocalDate(), LoanActivityState.PERFORMING.name()))
                .rowMapper(new BeanPropertyRowMapper<>(DueLoanRepaymentDto.class))
                .build();
    }

    @Bean
    public ItemReader<DueLoanRepaymentDto> getAllLoanSchedulesDueInNext7Days(DataSource dataSource) {
        LocalDate dueDate = LocalDate.now().atStartOfDay().plusDays(7).toLocalDate();
        return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>()
                .name("loanSchedulesDueIn7Days_Reader")
                .dataSource(dataSource)
                .sql(String.format(LOAN_REPAYMENT_REMINDER_SQL_QUERY, LoanRepaymentStatus.NOT_DUE.name(), dueDate.toString(), LoanActivityState.PERFORMING.name()))
                .rowMapper(new BeanPropertyRowMapper<>(DueLoanRepaymentDto.class))
                .build();
    }

    @Bean
    public Step sendRemindersForAllLoanRepaymentsDueIn3DaysStep(DataSource dataSource) {
        return new StepBuilder("sendRemindersForAllLoanRepaymentsDueIn3Days_Step", jobRepository)
                .<DueLoanRepaymentDto, DueLoanRepaymentDto>chunk(10, transactionManager)
                .reader(getAllLoanSchedulesDueInNext3Days(dataSource))
                .writer(new LoanRepaymentDueIn3DaysEmailReminderSender(objectMapper, emailNotificationSender, systemUserAuthenticationService, retrieveAllUsersByUserIdsService, commonUtil, ""))
                .build();
    }

    @Bean
    public Step sendRemindersForAllLoanRepaymentsDueIn5DaysStep(DataSource dataSource) {
        return new StepBuilder("sendRemindersForAllLoanRepaymentsDueIn5Days_Step", jobRepository)
                .<DueLoanRepaymentDto, DueLoanRepaymentDto>chunk(10, transactionManager)
                .reader(getAllLoanSchedulesDueInNext5Days(dataSource))
                .writer(new LoanRepaymentDueIn5DaysEmailReminderSender(objectMapper, emailNotificationSender, systemUserAuthenticationService, retrieveAllUsersByUserIdsService, commonUtil, ""))
                .build();
    }

    @Bean
    public Step sendRemindersForAllLoanRepaymentsDueIn7DaysStep(DataSource dataSource) {
        return new StepBuilder("sendRemindersForAllLoanRepaymentsDueIn7Days_Step", jobRepository)
                .<DueLoanRepaymentDto, DueLoanRepaymentDto>chunk(10, transactionManager)
                .reader(getAllLoanSchedulesDueInNext7Days(dataSource))
                .writer(new LoanRepaymentDueIn7DaysEmailReminderSender(objectMapper, emailNotificationSender, systemUserAuthenticationService, retrieveAllUsersByUserIdsService, commonUtil, ""))
                .build();
    }

    @Bean
    public Step sendPenaltyNotificationEmailForAllPastDuePaymentsStep(DataSource dataSource) {
        return new StepBuilder("sendPenaltyNotificationEmailForAllPastDuePayments_Step", jobRepository)
                .<DueLoanRepaymentDto, DueLoanRepaymentDto>chunk(10, transactionManager)
                .reader(getAllUnPaidSchedulesOlderThan3Days(dataSource))
                .writer(new PenaltyNotificationEmailSender(objectMapper, emailNotificationSender, systemUserAuthenticationService, retrieveAllUsersByUserIdsService, commonUtil,""))
                .build();
    }
}