package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;

@Service
public class DashboardFilterService {
    private final LoanRepository loanRepository;
    private final SystemEventsAuditService systemEventsAuditService;
    private final LoanActivityRepository loanActivityRepository;

    public DashboardFilterService(LoanRepository loanRepository, SystemEventsAuditService systemEventsAuditService, LoanActivityRepository loanActivityRepository) {
        this.loanRepository = loanRepository;
        this.systemEventsAuditService = systemEventsAuditService;
        this.loanActivityRepository = loanActivityRepository;
    }

    // RECORDS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansApprovedByMe(UUID userId, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, Pageable pageable){
        Page<LoanResponseBodyDto> loanBodyResponse = loanRepository.findByApprovedByIdAndIsLoanRecordOrderByApprovedDateDesc(userId, true, pageable)
                .map(loan ->{
                LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                loanResponse.setLoan(convertModelToDto(loan));
                loanResponse.setLoanAccount(loan.getLoanAccount());
                loanResponse.setLoanId(loan.getLoanId());
                loanResponse.setLoanStatus(loan.getApplicationStage());
                    loanResponse.setProductName(loan.getProductName());
                    loanResponse.setUpdatedOn(loan.getLastModifiedDate());

                logLoanActivities(loan, LoanActivityState.RETRIEVE, "getAllLoansApprovedByMe");
                recordSystemsAuditEvent(request, "getAllLoansApprovedByMe", loan.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
                return loanResponse;
        });
        if (loanBodyResponse.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),loanBodyResponse);
    }
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansApprovedByMeWithApplicationStage(UUID userId, RequestBodyWrapperDto request, LoanActivityState loanStatus, HttpServletRequest httpServletRequest, Pageable pageable){
        Page<LoanResponseBodyDto> loanBodyResponse = loanRepository.findByApprovedByIdAndApplicationStageAndIsLoanRecordOrderByApprovedDateDesc(userId, loanStatus, true, pageable)
                .map(loan ->{
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(loan));
                    loanResponse.setLoanAccount(loan.getLoanAccount());
                    loanResponse.setLoanId(loan.getLoanId());
                    loanResponse.setLoanStatus(loan.getApplicationStage());
                    loanResponse.setProductName(loan.getProductName());
                    loanResponse.setUpdatedOn(loan.getLastModifiedDate());

                    logLoanActivities(loan, LoanActivityState.RETRIEVE, "getAllLoansApprovedByMeWithApplicationStage");
                    recordSystemsAuditEvent(request, "getAllLoansApprovedByMeWithApplicationStage", loan.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loanBodyResponse.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),loanBodyResponse);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllApprovedLoansSystemWide(Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest){
        Page<LoanResponseBodyDto> loanResponseBodyDtos = loanRepository.findByRequestStatusAndIsLoanRecordOrderByApprovedDateDesc(RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {

                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllApprovedLoans");
                    recordSystemsAuditEvent(request, "getAllApprovedLoans", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loanResponseBodyDtos.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBodyDtos);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllApprovedLoansSystemWideWithApplicationStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState loanStatus,HttpServletRequest httpServletRequest){
        Page<LoanResponseBodyDto> loanResponseBodyDtos = loanRepository.findByApplicationStageAndIsLoanRecordOrderByApprovedDateDesc(loanStatus, pageable, true)
                .map(model -> {

                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllApprovedLoans");
                    recordSystemsAuditEvent(request, "getAllApprovedLoans", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loanResponseBodyDtos.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBodyDtos);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansInitiatedByUserAndStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState loanStatus, HttpServletRequest httpServletRequest){
        UserDto user = request.getPermission().getUser();
        Page<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdOrApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(
                user.getId(),loanStatus,RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansCreatedByUserAndOrStage");
                    recordSystemsAuditEvent(request, "getAllLoansCreatedByUserAndOrStage", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });

        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }


    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansInitiatedByUserWithApplicationStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState loanStatus, HttpServletRequest httpServletRequest){
        UserDto user = request.getPermission().getUser();
        Page<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(
                        UUID.fromString(user.getId().toString()),loanStatus,RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansInitiatedByUserWithApplicationStage");
                    recordSystemsAuditEvent(request, "getAllLoansInitiatedByUserWithApplicationStage", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });

        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansInitiatedSystemWide(Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findByRequestStatusAndIsLoanRequestOrderByDateCreated(RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansCreatedSystemWide");
                    recordSystemsAuditEvent(request, "getAllLoansCreatedSystemWide", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found!");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansInitiatedSystemWideWithApplicationStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState activityState, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByRequestStatusAndApplicationStageAndIsLoanRequestOrderByDateCreated(RequestStatusEnum.ACTIVE,activityState,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansInitiatedSystemWideWithApplicationStage");
                    recordSystemsAuditEvent(request, "getAllLoansInitiatedSystemWideWithApplicationStage", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansSentToMe(Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApproverAndRequestStatusAndIsLoanRequestOrderByDateCreated(String.valueOf(request.getPermission().getUser().getId()), RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansSentToMe");
                    recordSystemsAuditEvent(request, "getAllLoansSentToMe", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansSentToMeWithApplicationStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState loanState, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApproverAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(String.valueOf(request.getPermission().getUser().getId()),loanState, RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansSentToMeWithApplicationStage");
                    recordSystemsAuditEvent(request, "getAllLoansSentToMeWithApplicationStage", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansSentSystemWide(Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByRequestStatusAndIsLoanRequestOrderByDateCreated(RequestStatusEnum.ACTIVE, true,pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansSentSystemWide");
                    recordSystemsAuditEvent(request, "getAllLoansSentSystemWide", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansSentSystemWideWithApplicationStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState loanStatus, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(loanStatus, RequestStatusEnum.ACTIVE, true,pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansSentSystemWideWithApplicationStage");
                    recordSystemsAuditEvent(request, "getAllLoansSentSystemWideWithApplicationStage", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansByLastUpdatedOn(String startDate, String endDate, Pageable pageable, RequestBodyWrapperDto request,HttpServletRequest httpServletRequest){
        Timestamp fromDate = convertStringToTimestamp(startDate);
        Timestamp toDate = convertStringToTimestamp(endDate);
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByLastModifiedDateBetweenAndRequestStatus(fromDate, toDate, RequestStatusEnum.ACTIVE, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansByLastUpdatedOn");
                    recordSystemsAuditEvent(request, "getAllLoansByLastUpdatedOn", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusCode("0");
        statusDto.setStatusDesc("Success");

        return statusDto;
    }

    @Async
    protected void recordSystemsAuditEvent(RequestBodyWrapperDto request, String eventName, UUID loanId, LoanActivityState eventType, HttpServletRequest httpServletRequest) {
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(request.getPermission().getUser().getId());
        systemEventsAuditModel.setCreatedBy(request.getPermission().getUser().getUsername());
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());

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
        loanActivityModel.setLoanId(loan.getLoanId());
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
    private static Timestamp convertStringToTimestamp(String dateString) {
        String format = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";
        SimpleDateFormat dateFormat = new SimpleDateFormat(format);
        Date parsedDate = null;
        try {
            parsedDate = dateFormat.parse(dateString);
        } catch (ParseException e) {
            throw new BadRequestException("Invalid dateformat. Accepted format is YYYY-MM-dd HH:mm:ss");
        }
        return new Timestamp(parsedDate.getTime());
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> cancelLoan(UUID loanId, RequestBodyWrapperDto request,HttpServletRequest httpServletRequest) {
        LoanModel existingLoan = loanRepository.findByLoanIdAndRequestStatusAndIsLoanRequest(loanId, RequestStatusEnum.ACTIVE, true)
                .orElseThrow(() -> new NotFoundException("Loan with loan id: "+loanId+" not found"));

        existingLoan.setRequestStatus(RequestStatusEnum.INACTIVE);
        existingLoan.setDeleteBy(request.getPermission().getUser().getUsername());
        existingLoan.setDeletedById(request.getPermission().getUser().getId());
        existingLoan.setDeletedDate(getCurrentTimestamp());
        existingLoan.setApplicationStage(LoanActivityState.CANCELLED);

        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
        loanResponse.setLoan(null);
        loanResponse.setLoanAccount(null);
        loanResponse.setLoanId(null);

        loanRepository.save(existingLoan);

        //log loan activities
        logLoanActivities(existingLoan, LoanActivityState.CANCELLED,"cancelLoan");
        recordSystemsAuditEvent(request, "cancelLoan", loanId,LoanActivityState.CANCELLED, httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),loanResponse);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansCreatedBranchWide(String branch,Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApproverBranchAndRequestStatusAndIsLoanRequestOrderByDateCreated(branch, RequestStatusEnum.ACTIVE, true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    recordSystemsAuditEvent(request, "getAllLoansCreatedBranchWide", model.getLoanId(),LoanActivityState.RETRIEVE,httpServletRequest);
                    return loanResponse;
                });
        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansCreatedSystemWide(Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansCreatedSystemWide");
                    recordSystemsAuditEvent(request, "getAllLoansCreatedSystemWide", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });

        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansCreatedSystemWideWithApplicationStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState loanStatus, HttpServletRequest httpServletRequest) {
        Page<LoanResponseBodyDto> loans = loanRepository.findAllByApplicationStageAndRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(loanStatus, RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansCreatedSystemWide");
                    recordSystemsAuditEvent(request, "getAllLoansCreatedSystemWide", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });

        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansCreatedByUserAndApplicationStage(Pageable pageable, RequestBodyWrapperDto request, LoanActivityState loanStatus, HttpServletRequest httpServletRequest) {
        UserDto user = request.getPermission().getUser();
        Page<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndApplicationStageAndRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(
                        user.getId(),loanStatus,RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansCreatedByUserAndStage");
                    recordSystemsAuditEvent(request, "getAllLoansCreatedByUserAndStage", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });

        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoanRecordsCreatedByUser(Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        UserDto user = request.getPermission().getUser();
        Page<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndRequestStatusAndIsLoanRecordOrderByDateCreatedDesc(
                        user.getId(),RequestStatusEnum.ACTIVE,true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
                    loanResponse.setLoan(convertModelToDto(model));
                    loanResponse.setLoanAccount(model.getLoanAccount());
                    loanResponse.setLoanId(model.getLoanId());
                    loanResponse.setLoanStatus(model.getApplicationStage());
                    loanResponse.setProductName(model.getProductName());
                    loanResponse.setUpdatedOn(model.getLastModifiedDate());

                    logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoanRecordsCreatedByUser");
                    recordSystemsAuditEvent(request, "getAllLoanRecordsCreatedByUser", model.getLoanId(),LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                });

        if (loans.isEmpty())
            throw new NotFoundException("Loan record(s) not found");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }
}
