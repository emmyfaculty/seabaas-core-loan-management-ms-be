package com.bazaratech.seabaas.client.notificationTemplates;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.request.EmailNotificationRequestDto;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "email-notification-sender-api", url = "${client.integrations.email-notification-service-endpoint}", configuration = FeignClientConfig.class)
public interface EmailNotificationSenderFeignClient {
    @PostMapping(value = "${client.integrations.post-email-notification-uri}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<JsonNode> sendEmailNotification(@RequestBody EmailNotificationRequestDto emailNotificationRequestDto, @RequestHeader("Authorization") String accessToken);
}
