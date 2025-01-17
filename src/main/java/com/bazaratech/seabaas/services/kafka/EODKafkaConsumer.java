package com.bazaratech.seabaas.services.kafka;

import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.lms.OverdraftContractModel;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.OverdraftContractRepository;
import com.bazaratech.seabaas.services.EODInterestAccrualService;
import com.bazaratech.seabaas.services.EODLoanRepaymentService;
import com.bazaratech.seabaas.services.EODOverdraftService;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
//@Slf4j
public class EODKafkaConsumer {
    private final EODInterestAccrualService eodInterestAccrualService;
    private final EODOverdraftService eodOverdraftService;
    private final EODLoanRepaymentService eodLoanRepaymentService;
    private final ObjectMapper objectMapper;
    @Autowired
    private LoggerUtil log;

    Map<UUID, ProductResponseDto> inMemoryProductCache = new HashMap<>();


    public EODKafkaConsumer(EODInterestAccrualService eodInterestAccrualService, EODOverdraftService eodOverdraftService, LoanRepository loanRepository, OverdraftContractRepository overdraftContractRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, EODLoanRepaymentService eodLoanRepaymentService, ObjectMapper objectMapper) {
        this.eodInterestAccrualService = eodInterestAccrualService;
        this.eodOverdraftService = eodOverdraftService;
        this.eodLoanRepaymentService = eodLoanRepaymentService;
        this.objectMapper = objectMapper;
    }

    //@KafkaListener(topics = "${kafka.topic.loan-accrual}")
    public void consumeLoanAccrualMessage(Message<Object> kafkaMessage) {
        try {
            MessageHeaders headers = kafkaMessage.getHeaders();
            String accessToken = headers.get("accessToken", String.class);
            Boolean isLast = headers.get("isLast", Boolean.class);
            String topic = headers.get(KafkaHeaders.RECEIVED_TOPIC, String.class);
            String eodRunTriggerDtoJson = headers.get("eodRunTriggerDto", String.class);

            if (accessToken != null) {
                SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
                Authentication authentication = new UsernamePasswordAuthenticationToken("user", accessToken);
                securityContext.setAuthentication(authentication);
                SecurityContextHolder.setContext(securityContext);
            }

            log.info("Received Kafka message from topic: {} with token: {}", topic, accessToken);

            EODRunTriggerDto eodRunTriggerDto = objectMapper.readValue(eodRunTriggerDtoJson, EODRunTriggerDto.class);

            LoanModel disbursedLoan = objectMapper.convertValue(kafkaMessage.getPayload(), LoanModel.class);
            log.info("Consuming loan accrual message for loan: {} and EODRunTriggerDto: {}", objectMapper.writeValueAsString(disbursedLoan), objectMapper.writeValueAsString(eodRunTriggerDto));
            eodInterestAccrualService.processInterestAccrualForDisbursedLoans(
                    List.of(disbursedLoan),
                    eodRunTriggerDto,
                    inMemoryProductCache,
                    isLast
            );

        } catch (JsonProcessingException e) {
            log.error("Error parsing eodRunTriggerDto JSON: {}", e.getMessage());
        } catch (ClassCastException e) {
            log.error("Error casting payload to LoanModel: {}", e.getMessage());
        } catch (Exception e) {
            log.error("Error processing loan accrual message: {}", e.getMessage());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    //@KafkaListener(topics = "${kafka.topic.overdraft-accrual}", groupId = "${kafka.group-id}")
    public void consumeOverdraftAccrualMessage(Message<Object> kafkaMessage) {
        try {
            MessageHeaders headers = kafkaMessage.getHeaders();
            String authorizationToken = headers.get("accessToken", String.class);
            Boolean isLast = headers.get("isLast", Boolean.class);
            String topic = headers.get(KafkaHeaders.RECEIVED_TOPIC, String.class);
            String eodRunTriggerDtoJson = headers.get("eodRunTriggerDto", String.class);

            if (authorizationToken != null) {
                SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
                Authentication authentication = new UsernamePasswordAuthenticationToken("user", authorizationToken);
                securityContext.setAuthentication(authentication);
                SecurityContextHolder.setContext(securityContext);
            }

            log.info("Received Kafka message from topic: {} with token: {}", topic, authorizationToken);

            EODRunTriggerDto eodRunTriggerDto = objectMapper.readValue(eodRunTriggerDtoJson, EODRunTriggerDto.class);

            OverdraftContractModel activeOverdraftContracts = objectMapper.convertValue(kafkaMessage.getPayload(), OverdraftContractModel.class);

            log.info("Consuming overdraft accrual message from Kafka: {}", objectMapper.writeValueAsString(eodRunTriggerDto));
            eodOverdraftService.overdraftEODAccrualActivities(List.of(activeOverdraftContracts), eodRunTriggerDto, isLast);
        } catch (JsonProcessingException e) {
            log.error("Error parsing eodRunTriggerDto JSON: {}", e.getMessage());
        } catch (ClassCastException e) {
            log.error("Error casting payload to LoanModel: {}", e.getMessage());
        } catch (Exception e) {
            log.error("Error processing loan accrual message: {}", e.getMessage());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    //@KafkaListener(topics = "${kafka.topic.loan-repayment}", groupId = "${kafka.group-id}")
    public void consumeLoanRepaymentMessage(Message<Object> kafkaMessage) {
        try {
            MessageHeaders headers = kafkaMessage.getHeaders();
            String authorizationToken = headers.get("accessToken", String.class);
            Boolean isLast = headers.get("isLast", Boolean.class);
            String topic = headers.get(KafkaHeaders.RECEIVED_TOPIC, String.class);
            String eodRunTriggerDtoJson = headers.get("eodRunTriggerDto", String.class);

            if (authorizationToken != null) {
                SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
                Authentication authentication = new UsernamePasswordAuthenticationToken("user", authorizationToken);
                securityContext.setAuthentication(authentication);
                SecurityContextHolder.setContext(securityContext);
            }

            log.info("Received Kafka message from topic: {} with token: {}", topic, authorizationToken);

            EODRunTriggerDto eodRunTriggerDto = objectMapper.readValue(eodRunTriggerDtoJson, EODRunTriggerDto.class);

            List<LoanRepaymentScheduleModel> loansDueForRepayment = objectMapper.convertValue(kafkaMessage.getPayload(), new TypeReference<List<LoanRepaymentScheduleModel>>() {});

            log.info("Consuming loan repayment message from Kafka: {}", objectMapper.writeValueAsString(eodRunTriggerDto));
            eodLoanRepaymentService.processEODForDueRepayments(loansDueForRepayment, eodRunTriggerDto, inMemoryProductCache, isLast);

        } catch (JsonProcessingException e) {
            log.error("Error parsing eodRunTriggerDto JSON: {}", e.getMessage());
        } catch (ClassCastException e) {
            log.error("Error casting payload to LoanModel: {}", e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error processing loan accrual message: {}", e.getMessage());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    //@KafkaListener(topics = "${kafka.topic.overdraft-capitalization}", groupId = "${kafka.group-id}")
    public void consumeOverdraftCapitalizationMessage(Message<Object> kafkaMessage) {
        try {
            MessageHeaders headers = kafkaMessage.getHeaders();
            String authorizationToken = headers.get("accessToken", String.class);
            Boolean isLast = headers.get("isLast", Boolean.class);
            String topic = headers.get(KafkaHeaders.RECEIVED_TOPIC, String.class);
            String eodRunTriggerDtoJson = headers.get("eodRunTriggerDto", String.class);

            if (authorizationToken != null) {
                SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
                Authentication authentication = new UsernamePasswordAuthenticationToken("user", authorizationToken);
                securityContext.setAuthentication(authentication);
                SecurityContextHolder.setContext(securityContext);
            }

            log.info("Received Kafka message from topic: {} with token: {}", topic, authorizationToken);

            EODRunTriggerDto eodRunTriggerDto = objectMapper.readValue(eodRunTriggerDtoJson, EODRunTriggerDto.class);

            OverdraftContractModel activeOverdraftContracts = objectMapper.convertValue(kafkaMessage.getPayload(), OverdraftContractModel.class);

            log.info("Consuming overdraft capitalization message from Kafka: {}", objectMapper.writeValueAsString(eodRunTriggerDto));
            eodOverdraftService.overdraftEODCapitalizationActivities(List.of(activeOverdraftContracts), eodRunTriggerDto, isLast);
        } catch (JsonProcessingException e) {
            log.error("Error parsing eodRunTriggerDto JSON: {}", e.getMessage());
        } catch (ClassCastException e) {
            log.error("Error casting payload to LoanModel: {}", e.getMessage());
        } catch (Exception e) {
            log.error("Error processing loan accrual message: {}", e.getMessage());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }


}

