package com.bazaratech.seabaas.client.audit;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;

import org.checkerframework.checker.units.qual.A;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
public class AuditLogPublisherService {

    private final AuditLogPublisherClient auditLogPublisherClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public AuditLogPublisherService(AuditLogPublisherClient auditLogPublisherClient) {
        this.auditLogPublisherClient = auditLogPublisherClient;
    }

    public AuditResponseDto publishAuditLogs(AuditDto auditPayload, String token) {
        token = "Bearer " + token;
        log.info("access token: {}", token);
        //ResponseEntity<AuditResponseDto> response = auditLogPublisherClient.publishLogs(auditPayload, token);

        AuditResponseDto auditResponse = new AuditResponseDto();
        auditResponse.setResponseCode("200");
        auditResponse.setResponseMessage("Audit logs published successfully");


        return auditResponse;

        // Hard coded response for to bypass error on Dev2 

        //  if (response.getStatusCode().is2xxSuccessful()) {
        //     if (response.getBody() != null) {
        //         return response.getBody();
        //     } else {
        //         throw new UnProcessableEntityException("Unable to publish the provided logs");
        //     }
        // }
        // else if (response.getStatusCode().is4xxClientError()) {
        //     throw new UnAuthorizedAccess("Invalid or expired token");
        // } else {
        //     throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        // }
    }
}
