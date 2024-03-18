package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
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
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.google.gson.Gson;
import org.modelmapper.ModelMapper;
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
    private final LoanActivityRepository loanActivityRepository;

    public DashboardFilterService(LoanRepository loanRepository, SystemEventsAuditService systemEventsAuditService, LoanService loanService, LoanActivityRepository loanActivityRepository) {
        this.loanRepository = loanRepository;
        this.systemEventsAuditService = systemEventsAuditService;
        this.loanActivityRepository = loanActivityRepository;
    }

    // RECORDS
    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> allLoansApprovedByMe(UUID userId, RequestBodyWrapperDto request, UUID initiatorId){
        List<LoanResponseBodyDto> loanBodyResponse = loanRepository.findByApprovedByIdAndApplicationStageOrderByApprovedDateDesc(userId, LoanActivityState.PERFORMING)
                .stream().map(loan ->{
                LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                loanResponse.setLoan(convertModelToDto(loan));
                loanResponse.setLoanAccount(loan.getLoanAccount());
                loanResponse.setLoanId(loan.getLoanId());
                loanResponse.setLoanStatus(loan.getApplicationStage());

                logLoanActivities(loan, LoanActivityState.RETRIEVE, "allLoansApprovedByMe");
                recordSystemsAuditEvent(request, "allLoansApprovedByMe", loan.getLoanId(), LoanActivityState.RETRIEVE);
                return loanResponse;
        }).toList();
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),loanBodyResponse);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> allApprovedLoans(Pageable pageable, RequestBodyWrapperDto request){
        Page<LoanResponseBodyDto> loanResponseBodyDtos = loanRepository.findByApplicationStageOrderByApprovedDateDesc(LoanActivityState.PERFORMING, pageable)
                .map(model -> {

                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "allApprovedLoans");
                    recordSystemsAuditEvent(request, "allApprovedLoans", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBodyDtos);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> allLoansCreatedByUser(Pageable pageable, RequestBodyWrapperDto request, UUID initiatorId){
        Page<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndApplicationStageIsNotOrderByDateCreated(
                request.getPermission().getUser().getId(),LoanActivityState.DELETED, pageable)
                .map(model -> {

                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "allLoansCreatedByUser");
                    recordSystemsAuditEvent(request, "allLoansCreatedByUser", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> allLoansCreatedSystemWide(Pageable pageable, RequestBodyWrapperDto request) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApplicationStageIsNotOrderByDateCreated(LoanActivityState.DELETED, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "allLoansCreatedSystemWide");
                    recordSystemsAuditEvent(request, "allLoansCreatedSystemWide", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> allLoansSentToMe(Pageable pageable, RequestBodyWrapperDto request, UUID approverId) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApproverAndApplicationStageOrderByDateCreated(request.getPermission().getUser().getUsername(),LoanActivityState.PENDING, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "allLoansSentToMe");
                    recordSystemsAuditEvent(request, "allLoansSentToMe", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> allLoansSentSystemWide(Pageable pageable, RequestBodyWrapperDto request) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApplicationStageOrderByDateCreated(LoanActivityState.PENDING, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "allLoansSentSystemWide");
                    recordSystemsAuditEvent(request, "allLoansSentSystemWide", model.getLoanId(),LoanActivityState.RETRIEVE);
                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

    @Async
    protected void recordSystemsAuditEvent(RequestBodyWrapperDto request, String eventName, UUID loanId, LoanActivityState eventType) {
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(request.getPermission().getUser().getId());
        systemEventsAuditModel.setCreatedBy(request.getPermission().getUser().getUsername());

        systemEventsAuditService.createEvent(systemEventsAuditModel);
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

    public LoanDto convertModelToDto(LoanModel loanModel) {
        return fromEntity(loanModel);
    }

    public static LoanDto fromEntity(LoanModel loanModel) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanModel, LoanDto.class);
    }

    // Method to convert LoanDto to LoanModel entity
    public LoanModel toEntity(LoanDto loanDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDto, LoanModel.class);
    }
}
