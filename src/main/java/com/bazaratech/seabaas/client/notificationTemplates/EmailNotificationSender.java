package com.bazaratech.seabaas.client.notificationTemplates;

import com.bazaratech.seabaas.dto.request.EmailNotificationRequestDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import static com.bazaratech.seabaas.util.CommonUtil.getCurrentUserToken;
import static com.bazaratech.seabaas.util.CommonUtil.prependBearerToAccessToken;

@Service
@Slf4j
public class EmailNotificationSender {

    private final EmailNotificationSenderFeignClient emailNotificationSenderFeignClient;

    public EmailNotificationSender(EmailNotificationSenderFeignClient emailNotificationSenderFeignClient) {
        this.emailNotificationSenderFeignClient = emailNotificationSenderFeignClient;
    }

    public ResponseEntity<JsonNode> sendEmailNotification(EmailNotificationRequestDto emailRequestDto) {
        log.info("EmailNotificationSender | sendEmailNotification | Sending email notification| Payload {} ", emailRequestDto.toString());
        ResponseEntity<JsonNode> response = null;
        String token = getCurrentUserToken();

        try {
            response = emailNotificationSenderFeignClient.sendEmailNotification(emailRequestDto, prependBearerToAccessToken(token));
            if (!response.getStatusCode().is2xxSuccessful()) {
                log.error("EmailNotificationSender | sendEmailNotification | Notification sending failed with status code: {} ", response.getStatusCode());
                throw new InternalErrorException("Notification sending failed with status code: "+ response.getStatusCode());
            }
        } catch(Exception exception){
            log.error("EmailNotificationSender | sendEmailNotification | Exception occurred while sending email notifications: Exception: {} ", exception.getLocalizedMessage());
            throw new InternalErrorException("Exception occurred while sending email notifications: Exception: " + exception.getLocalizedMessage());
        }
        log.info("EmailNotificationSender | sendEmailNotification | Email notification sent successfully...");
        return response;
    }
}
