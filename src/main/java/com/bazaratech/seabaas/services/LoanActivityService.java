package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class LoanActivityService {
    private final LoanActivityRepository loanActivityRepository;
    private final SystemEventsAuditService systemEventsAuditService;

    public LoanActivityService(LoanActivityRepository loanActivityRepository, SystemEventsAuditService systemEventsAuditService) {
        this.loanActivityRepository = loanActivityRepository;
        this.systemEventsAuditService = systemEventsAuditService;
    }
    public ResponseBodyWrapperDto<List<LoanActivityModel>> getLoanActivityByLoanId(UUID loanId, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile){
        //LoanModel loan = new LoanModel();
        //loan.setLoanId(loanId);
        List<LoanActivityModel> loanActivity = loanActivityRepository.findAllByLoanId(loanId);
        recordSystemsAuditEvent(request, loanId, httpServletRequest);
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
    protected void recordSystemsAuditEvent(RequestBodyWrapperDto request, UUID loanId, HttpServletRequest httpServletRequest) {
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription("getLoanActivityByLoanId");
        systemEventsAuditModel.setEventType(LoanActivityState.INITIATED);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(request.getPermission().getUser().getId());
        systemEventsAuditModel.setActorUsername(request.getPermission().getUser().getUsername());
        systemEventsAuditModel.setCreatedBy(request.getPermission().getUser().getUsername());
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditService.createEvent(systemEventsAuditModel);
    }
}
