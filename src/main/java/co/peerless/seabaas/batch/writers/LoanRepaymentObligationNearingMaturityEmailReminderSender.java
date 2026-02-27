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

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static co.peerless.seabaas.services.EmailNotificationService.EMAIL_MEDIUM;
import static co.peerless.seabaas.services.EmailNotificationService.MESSAGE;
import static co.peerless.seabaas.util.CommonUtil.containsValidEmail;

/**
 * Component responsible for sending email reminders to borrowers whose loan repayment obligations
 * are nearing maturity.
 * <p>
 * This component checks for loans whose repayment obligations are approaching their maturity date
 * and sends an email reminder to the borrower to notify them about the upcoming repayment due date.
 * It implements {@link ItemWriter} to be used in batch processing, allowing for handling of multiple
 * loan records at once.
 * </p>
 **/
@Slf4j
@Component
public class LoanRepaymentObligationNearingMaturityEmailReminderSender implements ItemWriter<DueLoanRepaymentDto> {

    private final ObjectMapper objectMapper;
    private final EmailNotificationSender emailNotificationSender;
    private final String CLASS_NAME = "LoanRepaymentObligationNearingMaturityEmailReminderSender";
    private final String emailTemplate;
    private final String emailSubject;
    private final CommonUtil commonUtil;
    private final String internalNotificationEmailAddress;

    public LoanRepaymentObligationNearingMaturityEmailReminderSender(ObjectMapper objectMapper, EmailNotificationSender emailNotificationSender,
                                                                     CommonUtil commonUtil,
                                                                     @Value("${notifications.email.templateCodes.loan-repayment-reminder-imminent-obligation-template}") String emailTemplate,
                                                                     @Value("${notifications.email-subject.loan-repayment-reminder-imminent-obligation-template-subject}") String imminentObligationEmailSubject,
                                                                     @Value("${notifications.email.internal-notification-email-address}") String internalNotificationEmailAddress) {
        this.objectMapper = objectMapper;
        this.emailNotificationSender = emailNotificationSender;
        this.emailTemplate = emailTemplate;
        this.emailSubject = imminentObligationEmailSubject;
        this.commonUtil = commonUtil;
        this.internalNotificationEmailAddress = internalNotificationEmailAddress;
    }

    @Override
    public void write(Chunk<? extends DueLoanRepaymentDto> schedules) {
        if (!schedules.isEmpty()) {
            log.info("Total loan repayments obligations: {}", schedules.getItems().size());
            for (DueLoanRepaymentDto schedule : schedules) {
                log.info("{} | sending repayment reminder for loanId [{}] and schedule id [{}]", CLASS_NAME, schedule.getLoanId(), schedule.getId());
                try {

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
                        requestData.put("currency", schedule.getCurrency());
                        requestData.put("totalOutstanding", totalAmount);
                        requestData.put("expiryDate", String.valueOf(schedule.getGracePeriod()));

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
                        if (response != null && !response.getStatusCode().is2xxSuccessful()) {
                            if (response.getBody().has(MESSAGE))
                                errors = response.getBody().get(MESSAGE).asText();
                        }
                        commonUtil.persistEmailNotifications(schedule.getLoanId(), null, schedule.getStatus(), recipientEmails, NotificationEventType.LOAN_OBLIGATION_NEARING_MATURITY_EVENT, requestData, response, errors);

                    }
                } catch (Exception e) {
                    log.error("{} | An error occurred while sending email notification: {}", CLASS_NAME, e.getLocalizedMessage());
                }
            }
        }
    }

    public static String sanitizeEmail(Object input) {
        if (input == null) return null;

        String email;

        if (input instanceof String) {
            email = (String) input;
        } else if (input instanceof String[] array && array.length > 0) {
            email = array[0];
        } else if (input instanceof java.util.List<?> list && !list.isEmpty()) {
            Object first = list.get(0);
            email = (first instanceof String) ? (String) first : null;
        } else {
            return null;
        }

        if (email == null || email.trim().isEmpty()) return null;

        email = email.trim();
        if (email.equalsIgnoreCase("null") || email.equalsIgnoreCase("[]")) return null;

        return email;
    }
}
