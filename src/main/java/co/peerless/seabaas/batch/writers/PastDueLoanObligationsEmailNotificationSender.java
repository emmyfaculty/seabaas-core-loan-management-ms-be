package co.peerless.seabaas.batch.writers;

import co.peerless.seabaas.client.notificationTemplates.EmailNotificationSender;
import co.peerless.seabaas.dto.DueLoanRepaymentDto;
import co.peerless.seabaas.dto.request.EmailNotificationRequestDto;
import co.peerless.seabaas.dto.request.Personalization;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.Constants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.json.JSONObject;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static co.peerless.seabaas.services.EmailNotificationService.EMAIL_MEDIUM;
import static co.peerless.seabaas.services.EmailNotificationService.MESSAGE;
import static co.peerless.seabaas.util.CommonUtil.containsValidEmail;

/**
 * Component responsible for sending email notifications to borrowers whose loan repayment obligations
 * are past due.
 * <p>
 * This component processes a list of loans whose repayment obligations are overdue and sends email
 * notifications to the corresponding borrowers, informing them of their overdue payments and the
 * importance of settling their obligations promptly inorder to avoid penalties.
 * </p>
 **/
@Slf4j
@Component
public class PastDueLoanObligationsEmailNotificationSender implements ItemWriter<DueLoanRepaymentDto> {

    private final ObjectMapper objectMapper;
    private final EmailNotificationSender emailNotificationSender;
    private final String CLASS_NAME = "PastDueLoanObligationsEmailNotificationSender";
    private final String emailTemplate;
    private final String emailSubject;
    private final CommonUtil commonUtil;
    private final String numberOfDaysToPenalize;
    private final String internalNotificationEmailAddress;

    public PastDueLoanObligationsEmailNotificationSender(ObjectMapper objectMapper, EmailNotificationSender emailNotificationSender,
                                                         CommonUtil commonUtil,
                                                         @Value("${notifications.email.templateCodes.loan-repayment-reminder-penal-charges-on-past-due-obligations}") String emailTemplate,
                                                         @Value("${notifications.email.number-of-days-to-penalty-application-on-past-due-obligation}") String numberOfDaysToPenalize,
                                                         @Value("${notifications.email-subject.loan-repayment-reminder-penal-charges-on-past-due-obligations-subject}") String pastDueObligationEmailSubject,
                                                         @Value("${notifications.email.internal-notification-email-address}") String internalNotificationEmailAddress) {
        this.objectMapper = objectMapper;
        this.emailNotificationSender = emailNotificationSender;
        this.emailTemplate = emailTemplate;
        this.commonUtil = commonUtil;
        this.internalNotificationEmailAddress = internalNotificationEmailAddress;
        this.numberOfDaysToPenalize = numberOfDaysToPenalize;
        this.emailSubject = pastDueObligationEmailSubject;
    }

    @Override
    public void write(Chunk<? extends DueLoanRepaymentDto> pastDueSchedules) {
        if (!pastDueSchedules.isEmpty()) {
            log.info("Total - past due loan obligations: {}", pastDueSchedules.getItems().size());

            for (DueLoanRepaymentDto schedule : pastDueSchedules) {
                log.info("{} | sending repayment reminder for loanId [{}] and schedule id [{}]", CLASS_NAME, schedule.getLoanId(), schedule.getId());
                try {
                    int numberOfDaysToPenaltyApplication = 0;
                    if (StringUtils.isNotBlank(numberOfDaysToPenalize)) {
                        try {
                            numberOfDaysToPenaltyApplication = Integer.parseInt(numberOfDaysToPenalize);
                        } catch (Exception exception) {
                            log.error("{} | Exception occurred while value passed for number-Of-Days-To-Penalize | Exception details: {}", CLASS_NAME, exception.getLocalizedMessage());
                            return;
                        }
                    }
                    LocalDate penaltyDate;
                    if (schedule.getGracePeriod() != null) {
                        penaltyDate = schedule.getGracePeriod().atStartOfDay().plusDays(numberOfDaysToPenaltyApplication).toLocalDate();
                    } else {
                        penaltyDate = schedule.getDueDate().plusDays(numberOfDaysToPenaltyApplication);
                    }

                    List<Personalization> recipientEmails = new LinkedList<>();
                    if (StringUtils.isNotBlank(schedule.getRelationshipOfficerEmail())) {
                        Personalization personalization = Personalization.builder()
                                .name(StringUtils.isNotBlank(schedule.getRelationshipOfficerName()) ? schedule.getRelationshipOfficerName() : schedule.getRelationshipOfficerEmail())
                                .address(schedule.getRelationshipOfficerEmail())
                                .build();
                        recipientEmails.add(personalization);
                    }

                    if (containsValidEmail(schedule.getEmails())) {
                        List<String> emails = new ArrayList<>();
                        if (schedule.getEmails().contains("[")) {
                            try {
                                emails = objectMapper.readValue(schedule.getEmails(), new TypeReference<List<String>>() {});
                                for (String email : emails) {
                                    Personalization personalization = Personalization.builder()
                                            .name(schedule.getCustomerName())
                                            .address(email)
                                            .build();
                                    recipientEmails.add(personalization);
                                }
                            } catch (JsonProcessingException e) {
                                log.error("{} | An error occurred while parsing email addresses: {}", CLASS_NAME, e.getLocalizedMessage());
                            }
                        } else {
                            String sanitizeEmail = CommonUtil.sanitizeEmail(schedule.getEmails());
                            if (sanitizeEmail != null) {
                                Personalization personalization = Personalization.builder()
                                        .name(schedule.getCustomerName())
                                        .address(sanitizeEmail)
                                        .build();
                                recipientEmails.add(personalization);
                            }
                        }

                    }

                    // Include internal email address to be notified
                    if (containsValidEmail(internalNotificationEmailAddress)) {
                        Personalization personalization = Personalization.builder()
                                .name("All")
                                .address(internalNotificationEmailAddress)
                                .build();
                        recipientEmails.add(personalization);
                    }

                    String totalAmount = CommonUtil.totalAmountFormat(schedule.getTotalAmount());
                    log.info("Total amount: {}", totalAmount);

                    if (!recipientEmails.isEmpty()) {
                        JSONObject requestData = new JSONObject();
                        requestData.put("name", schedule.getCustomerName());
                        requestData.put("totalOutstanding", totalAmount);
                        requestData.put("currency", schedule.getCurrency());
                        requestData.put("expiryDate", String.valueOf(schedule.getGracePeriod()));
                        requestData.put("penaltyDate", String.valueOf(penaltyDate));

                        EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                        emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                        emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                        emailNotificationRequestDto.setSubject(emailSubject);
                        emailNotificationRequestDto.setData(requestData.toMap());
                        emailNotificationRequestDto.setTemplateCode(emailTemplate);

                        EmailNotificationRequestDto.Meta meta = new EmailNotificationRequestDto.Meta();
                        meta.setPersonalizations(recipientEmails);
                        emailNotificationRequestDto.setMeta(meta);

                        ResponseEntity<JsonNode> response = emailNotificationSender.sendEmailNotificationUsingSystemAccount(emailNotificationRequestDto);
                        String errors = null;
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            if (response.getBody().has(MESSAGE))
                                errors = response.getBody().get(MESSAGE).asText();
                        }
                        commonUtil.persistEmailNotifications(schedule.getLoanId(), null, schedule.getStatus(), recipientEmails, NotificationEventType.LOAN_PAST_DUE_OBLIGATION_EVENT, requestData, response, errors);
                    }
                } catch (Exception e) {
                    log.error("{} | An error occurred while sending email notification: {}", CLASS_NAME, e.getLocalizedMessage());
                }
            }
        }
    }
}
