package com.bazaratech.seabaas.services.kafka;

import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
//@Slf4j
public class EODKafkaProducer {
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;
    @Autowired
    private LoggerUtil log;

    @Autowired
    public EODKafkaProducer(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @SneakyThrows
    public CompletableFuture<SendResult<String, Object>> sendEODMessage(String topic, Object message, Boolean isLast, EODRunTriggerDto eodRunTriggerDto) {
        int acknowledged = 0;
        log.info("Sending message to Kafka topic: {}", topic);

        SecurityContext securityContext = SecurityContextHolder.getContext();

        String token = securityContext.getAuthentication().getCredentials().toString();
        String eodRunTriggerJson = "";
        try {
            eodRunTriggerJson = objectMapper.writeValueAsString(eodRunTriggerDto);
        } catch (JsonProcessingException e) {
            log.error("Error serializing EODRunTriggerDto to JSON: {}", e.getMessage());
        }
        org.springframework.messaging.Message<Object> kafkaMessage = MessageBuilder
                .withPayload(message)
                .setHeader(KafkaHeaders.TOPIC, topic)
                .setHeader("isLast", isLast != null ? isLast : Boolean.FALSE)
                .setHeader("accessToken", token)
                .setHeader("eodRunTriggerDto",eodRunTriggerJson)
                .build();

        try {
            log.info("Message sent to Kafka topic: {} successfully.", topic);
            return kafkaTemplate.send(kafkaMessage);
        } catch (Exception e) {
            log.error("Error while sending message to Kafka: {}", e.getMessage());
        }
        return null;
    }
}
