package com.bazaratech.seabaas.client.notificationTemplates;

import com.bazaratech.seabaas.client.auth.SystemUserAuthenticationService;
import com.bazaratech.seabaas.dto.request.EmailNotificationRequestDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import static com.bazaratech.seabaas.util.CommonUtil.getCurrentUserToken;
import static com.bazaratech.seabaas.util.CommonUtil.prependBearerToAccessToken;

@Service
@Slf4j
public class EmailNotificationSender {

    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private EmailNotificationSenderFeignClient emailNotificationSenderFeignClient;
    @Autowired
    private SystemUserAuthenticationService systemUserAuthenticationService;

    @Value("${credentials.system-account.username}")
    private String system_account_username;
    @Value("${credentials.system-account.password}")
    private String system_account_password;

    public ResponseEntity<JsonNode> sendEmailNotification(EmailNotificationRequestDto emailRequestDto) {
        try {
            log.info("EmailNotificationSender | sendEmailNotification | Sending email notification| Payload {} ", objectMapper.writeValueAsString(emailRequestDto));
        } catch (JsonProcessingException exception) {
            log.error("EmailNotificationSender | sendEmailNotification | JsonProcessingException: {}", exception.getLocalizedMessage());
        }
        ResponseEntity<JsonNode> response = null;
        String token = getCurrentUserToken();

        try {
            response = emailNotificationSenderFeignClient.sendEmailNotification(emailRequestDto, prependBearerToAccessToken(token));
            if (!response.getStatusCode().is2xxSuccessful()) {
                log.error("EmailNotificationSender | sendEmailNotification | Notification sending failed with status code: {} ", response.getStatusCode());
                //throw new InternalErrorException("Notification sending failed with status code: "+ response.getStatusCode());
            }
        } catch(Exception exception){
            log.error("EmailNotificationSender | sendEmailNotification | Exception occurred while sending email notifications: Exception: {} ", exception.getLocalizedMessage());
            //throw new InternalErrorException("Exception occurred while sending email notifications: Exception: " + exception.getLocalizedMessage());
        }
        log.info("EmailNotificationSender | sendEmailNotification | Email notification sent successfully...");
        return response;
    }

    public ResponseEntity<JsonNode> sendEmailNotificationUsingSystemAccount(EmailNotificationRequestDto emailRequestDto) {
        ResponseEntity<JsonNode> response = null;
        String accessToken = systemUserAuthenticationService.getSystemUserToken();
        if (accessToken != null) {
            try {
                response = emailNotificationSenderFeignClient.sendEmailNotification(emailRequestDto, prependBearerToAccessToken(accessToken));
                if (!response.getStatusCode().is2xxSuccessful()) {
                    log.error("EmailNotificationSender | sendEmailNotificationUsingSystemAccount | Notification sending failed with status code: {} ", response.getStatusCode());
                }
            } catch (Exception exception) {
                log.error("EmailNotificationSender | sendEmailNotificationUsingSystemAccount | Exception occurred while sending email notifications: Exception: {} ", exception.getLocalizedMessage());
            }
            log.info("EmailNotificationSender | sendEmailNotificationUsingSystemAccount | Email notification sent successfully...");
        }
        return response;
    }
}
