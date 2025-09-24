package co.peerless.seabaas.batch;

import co.peerless.seabaas.batch.writers.LoanRepaymentObligationNearingMaturityEmailReminderSender;
import co.peerless.seabaas.batch.writers.PastDueLoanObligationsEmailNotificationSender;
import co.peerless.seabaas.client.notificationTemplates.EmailNotificationSender;
import co.peerless.seabaas.dto.DueLoanRepaymentDto;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Configuration class that defines the Spring Batch job for sending loan repayment email notifications.
 * <p>
 * This class is responsible for configuring the batch job that handles sending email notifications to borrowers
 * whose loan repayments nearing maturity or overdue. The job includes steps to fetch overdue loans, process that data
 * to generate email content, and send out the email notifications to the borrowers.
 * </p>
 **/
 @Configuration
@Slf4j
@RequiredArgsConstructor
public class EmailRepaymentNotificationConfig {

    String LOAN_REPAYMENT_REMINDER_SQL_QUERY = "SELECT loan.lm_id as loan_id, loan.lm_relationship_officer as relationship_officer_id, loan.lm_relationship_officer_name as relationship_officer_name, loan.lm_relationship_officer_email as relationship_officer_email, loan.lm_status as status, lr.lm_payment_status as payment_status, lr.lm_id as id, lr.lm_grace_period as grace_period, " +
            "            loan.lm_customer_name as customer_name, lr.lm_due_date as due_date,  lr.lm_principal as principal, lr.lm_interest as interest, " +
            "            lr.lm_fees as fees, lr.lm_total_amount as total_amount, loan.lm_email as emails " +
            "             from lm_loan_repayment_schedule lr " +
            "                        inner join lm_loan loan on loan.lm_id = lr.lm_loan_id " +
            "                        where lm_payment_status = '%s' AND lr.lm_grace_period IN (%s) AND lr.lm_is_deleted = false " +
            "             AND loan.lm_application_stage = '%s'";

    String LOAN_REPAYMENT_PENALTY_SQL_QUERY = "SELECT loan.lm_id as loan_id, loan.lm_relationship_officer as relationship_officer_id, loan.lm_relationship_officer_name as relationship_officer_name, loan.lm_relationship_officer_email as relationship_officer_email, loan.lm_status as status, lr.lm_payment_status as payment_status, lr.lm_id as id, lr.lm_grace_period as grace_period, " +
            "            loan.lm_customer_name as customer_name, lr.lm_due_date as due_date,  lr.lm_principal as principal, lr.lm_interest as interest, " +
            "            lr.lm_fees as fees, lr.lm_total_amount as total_amount, loan.lm_email as emails " +
            "             from lm_loan_repayment_schedule lr " +
            "                        inner join lm_loan loan on loan.lm_id = lr.lm_loan_id " +
            "                        where lm_payment_status IN ('PARTIALLY_PAID', 'DUE', 'LATE') AND lr.lm_grace_period IN (%s) AND lr.lm_is_deleted = false " +
            "             AND loan.lm_application_stage = '%s'";

    private final String CLASS_NAME = "EmailRepaymentNotificationConfig";
    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final EmailNotificationSender emailNotificationSender;
    private final CommonUtil commonUtil;
    @Value("${notifications.email.days-left-to-loan-repayment}")
    private String daysLeftToloanRepayment;
    @Value("${notifications.email.days-past-due-obligation-for-loan-repayment}")
    private String daysInPastLoanDueObligation;
    @Value("${notifications.email.templateCodes.loan-repayment-reminder-imminent-obligation-template}")
    private String imminentObligationEmailTemplate;
    @Value("${notifications.email.templateCodes.loan-repayment-reminder-penal-charges-on-past-due-obligations}")
    private String pastDueObligationEmailTemplate;
    @Value("${notifications.email.number-of-days-to-penalty-application-on-past-due-obligation}")
    private String numberOfDaysToPenalize;
    @Value("${notifications.email.internal-notification-email-address}")
    private String internalNotificationEmailAddress;
    @Value("${notifications.email-subject.loan-repayment-reminder-penal-charges-on-past-due-obligations-subject}")
    private String pastDueObligationEmailSubject;
    @Value("${notifications.email-subject.loan-repayment-reminder-imminent-obligation-template-subject}")
    private String imminentObligationEmailSubject;

    @Bean
    public Job innitiateEmailNotificationForLoanRepaymentUpdates_Job() {

//        return new JobBuilder("initiateEmailNotificationForLoanRepaymentUpdates_Job", jobRepository)
//                .preventRestart()
//                .incrementer(new RunIdIncrementer())
//                .start(sendRemindersForAllLoanRepaymentsObligationsNearingMaturityStep(dataSource))
//                .next(sendPenaltyNotificationEmailForAllPastDuePaymentsStep(dataSource))
//                .build();
        return null;
    }

    @Bean
    public ItemReader<DueLoanRepaymentDto> getAllLoanRepaymentsObligationsNearingMaturity(DataSource dataSource) {
        StringBuilder listOfDaysLeftToLoanRepaymentMaturityString = new StringBuilder();
        HashSet<Integer> setOfDaysLeftToLoanRepaymentMaturity = new HashSet<>();
        if (StringUtils.isNotBlank(daysLeftToloanRepayment)) {
            for (String day : daysLeftToloanRepayment.split(",")) {
                try {
                    setOfDaysLeftToLoanRepaymentMaturity.add(Integer.parseInt(day));
                } catch (Exception exception) {
                    log.error("{} | getAllLoanRepaymentsObligationsNearingMaturity_Reader | Exceptions parsing list of days left to loan repayment maturity: {}", CLASS_NAME, exception.getLocalizedMessage());
                }
            }
        }

        if (!setOfDaysLeftToLoanRepaymentMaturity.isEmpty()) {
            AtomicInteger index = new AtomicInteger();
            setOfDaysLeftToLoanRepaymentMaturity.forEach(dayInput -> {
                index.incrementAndGet();
                listOfDaysLeftToLoanRepaymentMaturityString.append("'").append(LocalDate.now().atStartOfDay().plusDays(dayInput).toLocalDate()).append("'");
                if (index.get() < setOfDaysLeftToLoanRepaymentMaturity.size()) {
                    listOfDaysLeftToLoanRepaymentMaturityString.append(",");
                }
            });
        }

        if (listOfDaysLeftToLoanRepaymentMaturityString.isEmpty()) {
            return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>().build();
        }
//        return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>()
//                .name("getAllLoanRepaymentsObligationsNearingMaturity_Reader")
//                .dataSource(dataSource)
//                .sql(String.format(LOAN_REPAYMENT_REMINDER_SQL_QUERY, LoanRepaymentStatus.NOT_DUE.name(), listOfDaysLeftToLoanRepaymentMaturityString, LoanActivityState.PERFORMING.name()))
//                .rowMapper(new BeanPropertyRowMapper<>(DueLoanRepaymentDto.class))
//                .build();
        return null;
    }

    @Bean
    public ItemReader<DueLoanRepaymentDto> getAllPastDueLoanObligations(DataSource dataSource) {
        StringBuilder listOfDaysPastLoanDueObligationString = new StringBuilder();
        HashSet<Integer> setOfDaysInPastLoanDueObligation = new HashSet<>();
        if (StringUtils.isNotBlank(daysInPastLoanDueObligation)) {
            for (String day : daysInPastLoanDueObligation.split(",")) {
                try {
                    setOfDaysInPastLoanDueObligation.add(Integer.parseInt(day));
                } catch (Exception exception) {
                    log.error("{} | getAllPastDueLoanObligations | Exceptions parsing pastDueLoanObligation date string passed from the environment  : {}", CLASS_NAME,  exception.getLocalizedMessage());
                }
            }
        }

        if (!setOfDaysInPastLoanDueObligation.isEmpty()) {
            AtomicInteger index = new AtomicInteger();
            setOfDaysInPastLoanDueObligation.forEach(dayInput -> {
                index.incrementAndGet();
                listOfDaysPastLoanDueObligationString.append("'").append(LocalDate.now().atStartOfDay().minusDays(dayInput).toLocalDate()).append("'");
                if (index.get() < setOfDaysInPastLoanDueObligation.size()) {
                    listOfDaysPastLoanDueObligationString.append(",");
                }
            });
        }

        if (listOfDaysPastLoanDueObligationString.isEmpty()) {
            return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>().build();
        }
//        return new JdbcCursorItemReaderBuilder<DueLoanRepaymentDto>()
//                .name("getAllPastDueLoanObligations_Reader")
//                .dataSource(dataSource)
//                .sql(String.format(LOAN_REPAYMENT_PENALTY_SQL_QUERY, listOfDaysPastLoanDueObligationString, LoanActivityState.PERFORMING.name()))
//                .rowMapper(new BeanPropertyRowMapper<>(DueLoanRepaymentDto.class))
//                .build();
        return null;
    }

    @Bean
    public Step sendRemindersForAllLoanRepaymentsObligationsNearingMaturityStep(DataSource dataSource) {
//        return new StepBuilder("sendRemindersForAllLoanRepaymentsObligationsNearingMaturity_Step", jobRepository)
//                .<DueLoanRepaymentDto, DueLoanRepaymentDto>chunk(10, transactionManager)
//                .reader(getAllLoanRepaymentsObligationsNearingMaturity(dataSource))
//                .writer(new LoanRepaymentObligationNearingMaturityEmailReminderSender(objectMapper, emailNotificationSender, commonUtil, imminentObligationEmailTemplate, imminentObligationEmailSubject, internalNotificationEmailAddress))
//                .build();
        return null;

    }

    @Bean
    public Step sendPenaltyNotificationEmailForAllPastDuePaymentsStep(DataSource dataSource) {
//        return new StepBuilder("sendPenaltyNotificationEmailForAllPastDuePayments_Step", jobRepository)
//                .<DueLoanRepaymentDto, DueLoanRepaymentDto>chunk(10, transactionManager)
//                .reader(getAllPastDueLoanObligations(dataSource))
//                .writer(new PastDueLoanObligationsEmailNotificationSender(objectMapper, emailNotificationSender, commonUtil, pastDueObligationEmailTemplate, numberOfDaysToPenalize, pastDueObligationEmailSubject, internalNotificationEmailAddress))
//                .build();
        return null;
    }
}