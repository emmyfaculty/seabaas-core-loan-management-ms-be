package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.ApprovalByEnum;
import com.bazaratech.seabaas.enums.InitiatedByEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFilterStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import com.bazaratech.seabaas.util.LoanSpecifications;
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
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

    public static LoanDto fromEntity(LoanModel loanModel) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanModel, LoanDto.class);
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
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansByLastUpdatedOn(String startDate, String endDate, Pageable pageable, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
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
                    recordSystemsAuditEvent(request, "getAllLoansByLastUpdatedOn", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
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
    protected void logLoanActivities(LoanModel loan, LoanActivityState state, String method) {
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

    // Method to convert LoanDto to LoanModel entity
    public LoanModel toEntity(LoanDto loanDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDto, LoanModel.class);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> cancelLoan(UUID loanId, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        LoanModel existingLoan = loanRepository.findByLoanIdAndRequestStatusAndIsLoanRequest(loanId, RequestStatusEnum.ACTIVE, true)
                .orElseThrow(() -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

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
        logLoanActivities(existingLoan, LoanActivityState.CANCELLED, "cancelLoan");
        recordSystemsAuditEvent(request, "cancelLoan", loanId, LoanActivityState.CANCELLED, httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    //FILTERING LOAN RECORDS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansRecordsWithFilters(UUID userId, RequestBodyWrapperDto request, String username,
                                                                                    LoanFilterStatus loanStatus, String branch,
                                                                                    ApprovalByEnum sentTo, InitiatedByEnum initiatedBy,
                                                                                    Pageable pageable, HttpServletRequest httpServletRequest) {

        LoanActivityState applicationStage = getLoanState().getOrDefault(loanStatus, null);
        // Apply filters based on the provided parameters
        Page<LoanModel> loansPage = applyRecordFilters(userId, username, applicationStage, branch, sentTo, initiatedBy, pageable);

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = loansPage.map(model -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(convertModelToDto(model));
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());

            logLoanActivities(model, LoanActivityState.RETRIEVE, "getAllLoansRecordsWithFilters");
            recordSystemsAuditEvent(request, "getAllLoansRecordsWithFilters", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    private Page<LoanModel> applyRecordFilters(UUID userId, String username, LoanActivityState loanStatus,
                                         String branch, ApprovalByEnum sentTo, InitiatedByEnum initiatedBy,
                                         Pageable pageable) {
        // Implement filtering logic based on the provided parameters
        Specification<LoanModel> spec = Specification.where(null);
        //INITIATED
        if (initiatedBy != null) {
            if (initiatedBy.equals(InitiatedByEnum.ME)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("createdById"), userId)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (initiatedBy.equals(InitiatedByEnum.MY_TEAM) && branch != null) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("approverBranch"), branch)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (initiatedBy.equals(InitiatedByEnum.SYSTEM_WIDE)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }
        }

        //APPROVED BY
        if (sentTo != null) {
            if (sentTo.equals(ApprovalByEnum.ME)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("approvedById"), userId)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (sentTo.equals(ApprovalByEnum.MY_TEAM) && branch != null) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("approverBranch"), branch)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (sentTo.equals(ApprovalByEnum.SYSTEM_WIDE)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRecord"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }
        }
        return loanRepository.findAll(spec, pageable);
    }



    //FILTERING LOAN REQUESTS
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoanRequestsWithFilters(UUID userId, RequestBodyWrapperDto request, String username,
                                                                                           LoanFilterStatus loanStatus, String branch,
                                                                                           ApprovalByEnum sentTo, InitiatedByEnum initiatedBy,
                                                                                           Pageable pageable, HttpServletRequest httpServletRequest) {

        LoanActivityState applicationStage = getLoanState().getOrDefault(loanStatus, null);
        // Apply filters based on the provided parameters
        Page<LoanModel> loansPage = applyFilters(userId, username, applicationStage, branch, sentTo, initiatedBy, pageable);

        // Convert entities to DTOs
        Page<LoanResponseBodyDto> loanDtoPage = loansPage.map(loanRequest -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(convertModelToDto(loanRequest));
            loanResponse.setLoanAccount(loanRequest.getLoanAccount());
            loanResponse.setLoanId(loanRequest.getLoanId());
            loanResponse.setLoanStatus(loanRequest.getApplicationStage());
            loanResponse.setProductName(loanRequest.getProductName());
            loanResponse.setUpdatedOn(loanRequest.getLastModifiedDate());

            logLoanActivities(loanRequest, LoanActivityState.RETRIEVE, "getAllLoanRequestsWithFilters");
            recordSystemsAuditEvent(request, "getAllLoanRequestsWithFilters", loanRequest.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    private Page<LoanModel> applyFilters(UUID userId, String username, LoanActivityState loanStatus,
                                         String branch, ApprovalByEnum sentTo, InitiatedByEnum initiatedBy,
                                         Pageable pageable) {
        // Implement filtering logic based on the provided parameters
        Specification<LoanModel> spec = Specification.where(null);
        //INITIATED
        if (initiatedBy != null) {
            if (initiatedBy.equals(InitiatedByEnum.ME)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("createdById"), userId)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (initiatedBy.equals(InitiatedByEnum.MY_TEAM) && branch != null) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("approverBranch"), branch)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (initiatedBy.equals(InitiatedByEnum.SYSTEM_WIDE)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }
        }

        //SENT TO
        if (sentTo != null) {
            if (sentTo.equals(ApprovalByEnum.ME)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("approver"), userId)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (sentTo.equals(ApprovalByEnum.MY_TEAM) && branch != null) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("approverBranch"), branch)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }

            if (sentTo.equals(ApprovalByEnum.SYSTEM_WIDE)) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isLoanRequest"), true)
                ).and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("requestStatus"), RequestStatusEnum.ACTIVE)
                );
                if (loanStatus != null) {
                    spec = spec.and((root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
                    );
                }
            }
        }
        if (loanStatus != null){
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("applicationStage"), loanStatus)
            );
        }

        return loanRepository.findAll(spec, pageable);
    }

    public Map<LoanFilterStatus, LoanActivityState> getLoanState() {
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = new HashMap<>();
        loanStageStatus.put(LoanFilterStatus.DRAFT, LoanActivityState.DRAFT);
        loanStageStatus.put(LoanFilterStatus.PENDING, LoanActivityState.PENDING);
        loanStageStatus.put(LoanFilterStatus.REJECTED, LoanActivityState.REJECTED);
        loanStageStatus.put(LoanFilterStatus.PERFORMING, LoanActivityState.PERFORMING);
        loanStageStatus.put(LoanFilterStatus.NON_PERFORMING, LoanActivityState.NON_PERFORMING);

        return loanStageStatus;
    }
}
