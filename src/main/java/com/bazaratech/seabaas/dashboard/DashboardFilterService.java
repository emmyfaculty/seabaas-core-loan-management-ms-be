package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.LoanService;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import com.google.gson.Gson;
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

    public DashboardFilterService(LoanRepository loanRepository, SystemEventsAuditService systemEventsAuditService, LoanService loanService) {
        this.loanRepository = loanRepository;
        this.systemEventsAuditService = systemEventsAuditService;
        this.loanService = loanService;
    }

    public ResponseBodyWrapperDto<List<LoanDto>> getAllLoansApprovedByMe(String userId){
        List<LoanDto> loanDto = loanRepository.findByApprovedByOrderByApprovedDateDesc(userId).stream().map(loan ->{
            if (loan.getApplicationStage().equals(LoanActivityState.APPROVAL)) {
                recordSystemsAuditEvent(loanService.convertModelToDto(loan), "getAllLoansApprovedByMe", loan.getLoanId(), LoanActivityState.RETRIEVE);
                return loanService.convertModelToDto(loan);
            }else{
                return null;
            }
        }).toList();
        return new ResponseBodyWrapperDto<>(createStatusDto(),loanDto);
    }

    private ResponseStatusDto createStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

    @Async
    protected void recordSystemsAuditEvent(LoanDto newLoan, String eventName, UUID loanId, LoanActivityState eventType) {
        LoanModel loan = new LoanModel();
        loan.setLoanId(loanId);
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loan);
        systemEventsAuditModel.setDetails(new Gson().toJson(newLoan));
        systemEventsAuditModel.setActorId(newLoan.getCreatedById());
        systemEventsAuditModel.setCreatedBy(newLoan.getCreatedBy());

        systemEventsAuditService.persistEvents(systemEventsAuditModel);
    }
    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }
}
