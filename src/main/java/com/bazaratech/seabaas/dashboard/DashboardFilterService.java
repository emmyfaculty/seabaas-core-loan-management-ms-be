package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.LoanService;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import com.google.gson.Gson;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class DashboardFilterService {
    private final LoanRepository loanRepository;
    private final SystemEventsAuditService systemEventsAuditService;
    private final LoanService loanService;
    private final LoanActivityRepository loanActivityRepository;

    public DashboardFilterService(LoanRepository loanRepository, SystemEventsAuditService systemEventsAuditService, LoanService loanService, LoanActivityRepository loanActivityRepository) {
        this.loanRepository = loanRepository;
        this.systemEventsAuditService = systemEventsAuditService;
        this.loanService = loanService;
        this.loanActivityRepository = loanActivityRepository;
    }

    public ResponseBodyWrapperDto<List<LoanDto>> getAllLoansApprovedByMe(String userId, RequestBodyWrapperDto request){
        List<LoanDto> loanDto = loanRepository.findByApprovedByOrderByApprovedDateDesc(userId).stream().map(loan ->{
            if (loan.getApplicationStage().equals(LoanActivityState.APPROVAL)) {
                recordSystemsAuditEvent(request, "getAllLoansApprovedByMe", loan.getLoanId(), LoanActivityState.RETRIEVE);
                return loanService.convertModelToDto(loan);
            }else{
                return null;
            }
        }).toList();
        return new ResponseBodyWrapperDto<>(createStatusDto(),loanDto);
    }

    public ResponseBodyWrapperDto<Page<LoanDto>> listAllApprovedLoans(Pageable pageable, RequestBodyWrapperDto request){
        Page<LoanDto> loan = loanRepository.findByApplicationStageOrderByApprovedDateDesc(LoanActivityState.APPROVAL, pageable)
                .map(model -> {
                    logLoanActivities(model, LoanActivityState.RETRIEVE, "listAllApprovedLoans");
                    recordSystemsAuditEvent(request, "listAllApprovedLoans", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return loanService.convertModelToDto(model);
                });
        return new ResponseBodyWrapperDto<>(createStatusDto(), loan);
    }

    private ResponseStatusDto createStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

    @Async
    protected void recordSystemsAuditEvent(RequestBodyWrapperDto request, String eventName, UUID loanId, LoanActivityState eventType) {
        LoanModel loan = new LoanModel();
        loan.setLoanId(loanId);
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loan);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(request.getPermission().getUser().getId());
        systemEventsAuditModel.setCreatedBy(request.getPermission().getUser().getUsername());

        systemEventsAuditService.persistEvents(systemEventsAuditModel);
    }
    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    @Async
    protected void logLoanActivities(LoanModel loan, LoanActivityState state, String method){
        LoanActivityModel loanActivityModel = new LoanActivityModel();
        loanActivityModel.setCreatedBy(loan.getCreatedBy());
        loanActivityModel.setLoanId(loan);
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction(state); //The state depends on the loan approval level
        loanActivityModel.setCreatedById(loan.getCreatedById());
        loanActivityModel.setCommentText(method);
        loanActivityModel.setTenantId(loan.getTenantId());

        loanActivityRepository.save(loanActivityModel);

    }
}
