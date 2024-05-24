package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class LoanActivityService {
    private final LoanActivityRepository loanActivityRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    LocalDateTime startTime = LocalDateTime.now();
    Map<String, String> changedFields = new HashMap<>();

    public LoanActivityService(LoanActivityRepository loanActivityRepository, SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService) {
        this.loanActivityRepository = loanActivityRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
    }
    public ResponseBodyWrapperDto<List<LoanActivityModel>> getLoanActivityByLoanId(UUID loanId, HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token){

        startTime = LocalDateTime.now();
        List<LoanActivityModel> loanActivity = loanActivityRepository.findByLoanIdOrderByDateCreatedAsc(loanId);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest,
                "","",startTime,"retrieve-loan-activity-logs",changedFields.toString());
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

}
