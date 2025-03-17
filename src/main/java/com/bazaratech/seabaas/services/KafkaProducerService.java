package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.util.LoggerUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

/**
 * Service class responsible for producing messages to a Kafka topic.
 * <p>
 * This service interacts with Apache Kafka to send messages (events, notifications, etc.)
 * to a specified Kafka topic. Kafka producers are used to push data into Kafka topics, which
 * can then be consumed by Kafka consumers. This service abstracts the communication with Kafka
 * and provides an easy-to-use interface for sending messages to Kafka topics.
 * </p>
 **/
@Slf4j
@Service
public class KafkaProducerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
//    @Autowired
//    private LoggerUtil log;

    public KafkaProducerService(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void sendMessage(String message, String topic) {
        kafkaTemplate.send(topic, message);
        log.info("####### Kafka message sent: " + message);
    }
}
