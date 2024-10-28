package com.bazaratech.seabaas.batch.writers;

import com.bazaratech.seabaas.client.auth.SystemUserAuthenticationService;
import com.bazaratech.seabaas.client.notificationTemplates.EmailNotificationSender;
import com.bazaratech.seabaas.client.user.RetrieveAllUsersByUserIdsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.DueLoanRepaymentDto;
import com.bazaratech.seabaas.dto.request.EmailNotificationRequestDto;
import com.bazaratech.seabaas.dto.request.Personalization;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.Constants;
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

import static com.bazaratech.seabaas.services.EmailNotificationService.EMAIL_MEDIUM;
import static com.bazaratech.seabaas.services.EmailNotificationService.MESSAGE;
import static com.bazaratech.seabaas.util.CommonUtil.containsValidEmail;

@Slf4j
@Component
public class LoanRepaymentObligationNearingMaturityEmailReminderSender implements ItemWriter<DueLoanRepaymentDto> {

    private final ObjectMapper objectMapper;
    private final EmailNotificationSender emailNotificationSender;
    private final String CLASS_NAME = "LoanRepaymentObligationNearingMaturityEmailReminderSender";
    private final String emailTemplate;
    private final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService;
    private final SystemUserAuthenticationService systemUserAuthenticationService;
    private final CommonUtil commonUtil;
    private final String internalNotificationEmailAddress;

    public LoanRepaymentObligationNearingMaturityEmailReminderSender(ObjectMapper objectMapper, EmailNotificationSender emailNotificationSender,
                                                                     SystemUserAuthenticationService systemUserAuthenticationService,
                                                                     RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService,
                                                                     CommonUtil commonUtil,
                                                                     @Value("${notifications.email.templateCodes.loan-repayment-reminder-imminent-obligation-template}") String emailTemplate,
                                                                     @Value("${notifications.email.internal-notification-email-address}") String internalNotificationEmailAddress) {
        this.objectMapper = objectMapper;
        this.emailNotificationSender = emailNotificationSender;
        this.emailTemplate = emailTemplate;
        this.retrieveAllUsersByUserIdsService = retrieveAllUsersByUserIdsService;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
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

                    if (StringUtils.isNotBlank(schedule.getRelationshipOfficerId())) {
                        String accessToken = systemUserAuthenticationService.getSystemUserToken();
                        UserProfileDto[] users = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(schedule.getRelationshipOfficerId(), accessToken);
                        for (UserProfileDto userProfileDto : users) {
                            Personalization personalization = Personalization.builder()
                                    .name(String.format("%s%s", userProfileDto.getFirstname(), userProfileDto.getLastname()))
                                    .address(userProfileDto.getEmail())
                                    .build();
                            recipientEmails.add(personalization);
                        }
                    }

                    if (containsValidEmail(schedule.getEmails())) {
                        List<String> emails = new ArrayList<>();
                        try {
                            emails = objectMapper.readValue(schedule.getEmails(), new TypeReference<List<String>>() {
                            });
                        } catch (JsonProcessingException e) {
                            log.error("{} | An error occurred while parsing email addresses: {}", CLASS_NAME, e.getLocalizedMessage());
                        }

                        // Include internal email address to be notified
                        if (containsValidEmail(internalNotificationEmailAddress)) {
                            Personalization personalization = Personalization.builder()
                                    .name("All")
                                    .address(internalNotificationEmailAddress)
                                    .build();
                            recipientEmails.add(personalization);
                        }

                        for (String email : emails) {
                            Personalization personalization = Personalization.builder()
                                    .name(schedule.getCustomerName())
                                    .address(email)
                                    .build();
                            recipientEmails.add(personalization);
                        }

                        if (!recipientEmails.isEmpty()) {
                            JSONObject requestData = new JSONObject();
                            requestData.put("name", schedule.getCustomerName());
                            requestData.put("totalOutstanding", schedule.getTotalAmount());
                            requestData.put("expiryDate", String.valueOf(schedule.getGracePeriod()));

                            EmailNotificationRequestDto emailNotificationRequestDto = new EmailNotificationRequestDto();
                            emailNotificationRequestDto.setMedium(EMAIL_MEDIUM);
                            emailNotificationRequestDto.setService(Constants.SYSTEM_NAME);
                            emailNotificationRequestDto.setSubject("Loan Repayment Reminder - Important! ");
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
                            commonUtil.persistEmailNotifications(schedule.getLoanId(), null, schedule.getStatus(), recipientEmails, NotificationEventType.LOAN_REPAYMENT_REMINDER_EVENT, requestData, response, errors);
                        }
                    }
                } catch (Exception e) {
                    log.error("{} | An error occurred while sending email notification: {}", CLASS_NAME, e.getLocalizedMessage());
                }
            }
        }
    }
}
