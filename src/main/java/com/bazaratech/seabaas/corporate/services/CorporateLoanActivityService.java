package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.models.CorporateLoanActivityModel;
import com.bazaratech.seabaas.corporate.models.CorporateSystemEventsAuditModel;
import com.bazaratech.seabaas.corporate.repository.CorporateLoanActivityRepository;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class CorporateLoanActivityService {
    private final CorporateLoanActivityRepository loanActivityRepository;
    private final CorporateSystemEventsAuditService systemEventsAuditService;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    LocalDateTime startTime = LocalDateTime.now();

    public CorporateLoanActivityService(CorporateLoanActivityRepository loanActivityRepository, CorporateSystemEventsAuditService systemEventsAuditService, SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService) {
        this.loanActivityRepository = loanActivityRepository;
        this.systemEventsAuditService = systemEventsAuditService;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
    }
    public ResponseBodyWrapperDto<List<CorporateLoanActivityModel>> getLoanActivityByLoanId(UUID loanId, HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token){

        startTime = LocalDateTime.now();
        List<CorporateLoanActivityModel> loanActivity = loanActivityRepository.findByLoanIdOrderByDateCreatedAsc(loanId);
        recordSystemsAuditEvent("", loanId, httpServletRequest, userProfile);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest,
                "","",startTime,"retrieve-loan-activity-logs");
        //log.info("LoanActivityService | getLoanActivityByLoanId | AuditLog Response: {}", new Gson().toJson(responseDto));
        return new ResponseBodyWrapperDto<>(createStatusResponse(), loanActivity);
    }

    private ResponseStatusDto createStatusResponse() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusDesc("Success");
        statusDto.setStatusCode("0");

        return statusDto;
    }
    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    @Async
    protected void recordSystemsAuditEvent(String request, UUID loanId, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        CorporateSystemEventsAuditModel systemEventsAuditModel = new CorporateSystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription("getLoanActivityByLoanId");
        systemEventsAuditModel.setEventType(LoanActivityState.INITIATED);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(userProfile.getId());
        systemEventsAuditModel.setActorUsername(userProfile.getEmail());
        systemEventsAuditModel.setCreatedBy(userProfile.getEmail());
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditService.createEvent(systemEventsAuditModel);
    }
}
