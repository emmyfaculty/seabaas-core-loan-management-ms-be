package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.dms.CollateralDocumentsClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.configs.PropConfigs;
import com.bazaratech.seabaas.corporate.services.CorporateLoanService;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.request.LoanCheckerRequestDto;
import com.bazaratech.seabaas.dto.request.LoanRestructureRequestDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.LoanLiquidationException;
import com.bazaratech.seabaas.exceptions.LoanRestructuringException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanRestructuringService {
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanService loanService;
    private final CorporateLoanService corporateLoanService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final ModelMapper modelMapper;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanActivityRepository loanActivityRepository;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final LoanAssetRepository loanAssetRepository;
    private final ChargeService chargeService;
    private final PropConfigs propConfigs;
    ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    public static final String POSTED_TAX_AMOUNT = "tax";
    public static final String POSTED_CHARGE_AMOUNT = "charge";
    private JournalResponseStatus journalResponseStatus;
    public static final String INTEREST_REPAYMENT = "Interest Repayment";
    public static final String PRINCIPAL_REPAYMENT = "Principal Repayment";
    public static final String RESTRUCTURING_REQUEST_AUTHORITY = "BOOK_LOAN_OR_LIQUIDATE_LOAN_OR_WRITE_OFF_LOAN";
    public static final String REVIEW_RESTRUCTURING_REQUEST_AUTHORITY = "AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS";
    Map<String, String> changedFields = new HashMap<>();
    private final CollateralDocumentsClient collateralDocumentsClient;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    private final CommonUtil commonUtil;

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto>requestLoanRestructuring(LoanRestructureRequestDto request)  {

        try {
            UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

            validateThatUserHasTheRightAuthority(userProfileDto, true);

            if (!request.isRepaymentStartDateValid()) {
                throw new BadRequestException("Repayment start date cannot be before today");
            }

            Optional<LoanRestructuring> LoanRestructureHistory = loanRestructuringRepository
                    .findByOldLoanIdAndStatus(request.getLoanId(), RestructuringStatus.PENDING);
            if (LoanRestructureHistory.isPresent()) {
                throw new LoanRestructuringException("There is a pending restructure request on this loan",
                        HttpStatus.BAD_REQUEST);
            }

            LoanModel oldLoan = loanRepository.findByLoanIdAndStatus(request.getLoanId(), LoanStatus.DISBURSED)
                    .orElseThrow(() -> new LoanRestructuringException("Loan has not been disbursed yet",
                            HttpStatus.BAD_REQUEST));

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan, token);


            validateOutstandingBalance(request.getOutstandingBalance(), loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());

            RequestBodyWrapperDto requestWrapper = buildLoanRequest(request, oldLoan);


            ResponseBodyWrapperDto<LoanResponseBodyDto> loanCreationResp;
            if (isACorporateLoan(oldLoan.getLoanTypeName())) {
                loanCreationResp = corporateLoanService.createLoanRequest(requestWrapper);
            } else {
                loanCreationResp = loanService.createLoan(requestWrapper);
            }

            //Create restructuring fee
            if (request.getCharges() != null && !request.getCharges().isEmpty()) {
                chargeService.createChargesInBulkByLoanId(request.getCharges(), userProfileDto,
                        loanCreationResp.getData().getRequestId(), true, AccountEventEnum.Restructuring);
            }

            LoanRestructuring loanRestructuring = buildLoanRestructuringModel(request,
                    loanCreationResp.getData().getRequestId(), request.getLoanId(), userProfileDto,
                    loanOutstandingBalanceDto);
            loanRestructuringRepository.save(loanRestructuring);

            try {
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                        mapper.writeValueAsString(request), "", LocalDateTime.now(), "Request-loan-restructure",
                        changedFields.toString(), CommonUtil.safeUUIDConverter(oldLoan.getLoanId()), loanRestructuring.getCustomerId(), loanRestructuring.getAcctNo(), httpServletRequest);
            } catch (JsonProcessingException e) {
                log.error("Error while populating audit log: {}", e.getMessage());
            }
            return loanCreationResp;
        } catch (BadRequestException | LoanRestructuringException e) {
            log.error("An error occurred while requesting loan restructuring: {}", e.getMessage(), e);
            throw e; // Re-throw to ensure transaction rollback
        } catch (Exception e) {
            log.error("An unexpected error occurred while requesting loan restructuring: {}", e.getMessage(), e);
            throw new LoanRestructuringException("An unexpected error occurred while processing the loan restructuring request - " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR, e);
        }
    }

    public ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> fetchLoanRestructuringByLoanId(UUID loanId) {
        List<LoanRestructuring> loanRestructuringList = loanRestructuringRepository.findByLoanIdOrOldLoanId(loanId);
        List<LoanRestructureHistoryResponseDto> response = new ArrayList<>();

        loanRestructuringList.forEach(loanRestructuring -> {
            LoanRestructureHistoryResponseDto dto = modelMapper.map(loanRestructuring, LoanRestructureHistoryResponseDto.class);
            response.add(dto);
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);

    }

    public ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> fetchLoanRestructuringByRequestId(UUID loanRequestId) {
        Optional<LoanRestructuring> loanRestructuring = loanRestructuringRepository.findByLoanRequestId(loanRequestId);
        List<LoanRestructureHistoryResponseDto> response = new ArrayList<>();
        if (loanRestructuring.isPresent()) {
            response = Collections
                    .singletonList(modelMapper.map(loanRestructuring.get(), LoanRestructureHistoryResponseDto.class));
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);

    }

    public ResponseBodyWrapperDto<RestructuringLoanResponseDto> retrieveLoanByLoanId(UUID loanId) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanModel existingLoan = loanRepository.findByLoanIdAndStatus(loanId, LoanStatus.DISBURSED).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " has not been disbursed"));

        RestructuringLoanResponseDto restructuringLoanResponseDto = buildRestructureLoanResponse(existingLoan, token);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "",
                LocalDateTime.now(), "retrieve-by-loanId-for-restructuring", changedFields.toString(), CommonUtil.safeUUIDConverter(loanId), "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), restructuringLoanResponseDto);

    }

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto> reviewLoanRestructuring(LoanCheckerRequestDto request,
                                                                               boolean byASuperUser) {

        try {
            UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

            validateThatUserHasTheRightAuthority(userProfileDto, false);
            LoanRestructuring loanRestructuring = null;
            if (byASuperUser) {
                loanRestructuring = loanRestructuringRepository
                        .findByLoanRequestIdAndStatus(request.getRequestId(), RestructuringStatus.INITIATED)
                        .orElseThrow(() -> new NotFoundException(String.format(
                                "There is no Pending restructure request for  request id: %s.", request.getRequestId())));
            } else {
                loanRestructuring = loanRestructuringRepository
                        .findByLoanRequestIdAndStatus(request.getRequestId(), RestructuringStatus.PENDING)
                        .orElseThrow(() -> new NotFoundException(String.format(
                                "There is no Pending restructure request for  request id: %s.", request.getRequestId())));
            }

            LoanRequestModel loanRequestModel = loanRequestRepository
                    .findByRequestIdAndStatus(request.getRequestId(), LoanStatus.PENDING_APPROVAL)
                    .stream().findFirst()
                    .orElseThrow(
                            () -> new LoanRestructuringException("Loan cannot be restructured", HttpStatus.BAD_REQUEST));

            LoanModel oldLoan = loanRepository.findByLoanIdAndStatus(loanRestructuring.getOldLoanId(), LoanStatus.DISBURSED)
                    .orElseThrow(() -> new LoanRestructuringException(
                            "Loan cannot be restructured. Kindly check loan status.", HttpStatus.BAD_REQUEST));

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan, token);

            if (loanOutstandingBalanceDto.getLoanRepaymentSchedule().isEmpty()) {
                throw new LoanRestructuringException("Loan has no repayment schedule", HttpStatus.NOT_ACCEPTABLE);
            }
            AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

            LoanResponseBodyDto loanResponse = setupRequestAndReviewRequest(loanRequestModel, request,
                    auditMetaInfoDto);

            if (loanResponse.getRequestId() == null) {
                throw new LoanRestructuringException("Loan cannot be restructured at this time.",
                        HttpStatus.INTERNAL_SERVER_ERROR);
            }

            loanRestructuring
                    .setReviewedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
            loanRestructuring.setReviewedById(userProfileDto.getId());
            loanRestructuring.setLastModifiedById(userProfileDto.getId());
            loanRestructuring.setLastModifiedBy(loanRestructuring.getReviewedBy());
            loanRestructuring.setLastModifiedDate(getCurrentTimestamp());
            loanRestructuring.setStatus(RestructuringStatus.REJECTED);
            String loanActivityState = "REJETED LOAN RESTRUCTURING";
            String loanActivityComment = "Rejected loan restructuring by ";
            String loanActivityNextAction = "PERFORMING";

            if (request.getApprovalStatus().equals(LoanActivityState.APPROVED)) {

                processPayment(loanRestructuring, oldLoan, loanRequestModel, loanResponse.getLoanAccount(),
                        request, auditMetaInfoDto);

                // close old newLoan
                oldLoan.setStatus(LoanStatus.CLOSED_RESCHEDULED);
                oldLoan.setApplicationStage(LoanActivityState.CLOSED);
                loanRepository.save(oldLoan);

                loanRestructuring.setStatus(RestructuringStatus.APPROVED);
                loanRestructuring.setLoanId(loanResponse.getLoanId());

                persistLoanRepaymentSchedule(loanOutstandingBalanceDto);

                loanActivityState = "APPROVED LOAN RESTRUCTURING";
                loanActivityComment = "Approved loan restructuring by ";
                loanActivityNextAction = "CLOSED_PAID_OFF";
            }

            loanRestructuringRepository.save(loanRestructuring);

            try {
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                        mapper.writeValueAsString(loanResponse.getLoan()),mapper.writeValueAsString(loanRequestModel),
                        LocalDateTime.now(),"Loan restructuring review",changedFields.toString(), auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(), auditMetaInfoDto.getLoanEntryInformation(), auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProductName(), loanRestructuring.getCustomerId(), loanRestructuring.getAcctNo(), httpServletRequest);
            } catch (JsonProcessingException e) {
                log.info("LoanRestructuringService | reviewLoanRestructuring | Exception: {}", e.getLocalizedMessage());
            }

            commonUtil.logLoanActivities(loanResponse.getLoanId(), loanActivityState, loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction, loanActivityRepository);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

        }catch (NotFoundException | LoanRestructuringException e) {
            log.error("An error occurred while reviewing loan restructuring: {}", e.getMessage(), e);
            throw e; // Re-throw to ensure transaction rollback
        } catch (Exception e) {
            log.error("An unexpected error occurred while reviewing loan restructuring: {}", e.getMessage(), e);
            throw new LoanRestructuringException("An unexpected error occurred while reviewing the loan restructuring request - " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR, e);
        }
    }

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanRestructureReview(UUID loanRequestId) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        if (userProfile.getIs_superuser()) {
            LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
            checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
            checkerRequestDto.setRequestId(loanRequestId);
            checkerRequestDto.setApproverComment("Superuser approval");

            commonUtil.logLoanActivities(loanRequestId, "INITIATED",
                    "Loan restructuring initiated by " + userProfile.getFirstname(), userProfile, "REVIEW",
                    loanActivityRepository);

            return reviewLoanRestructuring(checkerRequestDto, true);
        }

        fetchAndUpdateLoanRestructuringStatus(loanRequestId);

        return loanService.requestLoanReview(loanRequestId);
    }

    private void fetchAndUpdateLoanRestructuringStatus(UUID loanRequestId) {
        LoanRestructuring loanRestructuring = loanRestructuringRepository
                .findByLoanRequestIdAndStatus(loanRequestId, RestructuringStatus.INITIATED)
                .orElseThrow(() -> new NotFoundException(String.format(
                        "There is no loan restructure request in INITIATED mode for  request id: %s.", loanRequestId)));

        loanRestructuring.setStatus(RestructuringStatus.PENDING);
        loanRestructuringRepository.save(loanRestructuring);
    }

    private LoanResponseBodyDto setupRequestAndReviewRequest(LoanRequestModel loanRequestModel,
                                                             LoanCheckerRequestDto request,
                                                             AuditMetaInfoDto auditMetaInfoDto) {

        String branchCode = "HQ";
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        if (userProfile != null && userProfile.getBranch_code() != null) {
            branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        assert userProfile != null;
        loanRequestModel.setReviewedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setReviewedById(userProfile.getId());
        loanRequestModel.setReviewedDate(getCurrentTimestamp());
        loanRequestModel.setReviewer(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setReviewerBranch(branchCode);

        if (request.getApprovalStatus().equals(LoanActivityState.IN_ISSUE)) {
            loanRequestModel.setApplicationStage(LoanActivityState.IN_ISSUE);
            loanRequestModel.setStatus(LoanStatus.CLOSED_REJECTED);
            loanRequestModel
                    .setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            loanRequestModel.setLastModifiedById(userProfile.getId());
            loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
            LoanRequestModel updatedLoanRequest = loanRequestRepository.save(loanRequestModel);
            return  commonUtil.getLoanResponseBodyDto(updatedLoanRequest);
        }

        if (isACorporateLoan(loanRequestModel.getLoanTypeName())) {
            return corporateLoanService.initiateDisbursementAndApproval(loanRequestModel, request,
                    propConfigs, auditMetaInfoDto);
        } else {
            return loanService.initiateDisbursementAndApproval(loanRequestModel, request,
                    auditMetaInfoDto);
        }
    }

    private void persistLoanRepaymentSchedule(LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        for (LoanRepaymentScheduleModel model : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            for (OutstandingBalPaidPerScheduleDto obpps : loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList()) {
                if (model.getId().equals(obpps.getScheduleId())) {
                    model.setTotalAmountPaid(obpps.getTotalAmountPaid());
                    model.setInterestPaid(obpps.getInterestPaid());
                    model.setPrincipalPaid(obpps.getPrincipalPaid());
                    model.setPaymentStatus(obpps.getPaymentStatus());
                    model.setDateFullyPaid(LocalDate.now());
                    break;
                }
            }
        }
        loanRepaymentScheduleRepository.saveAll(loanOutstandingBalanceDto.getLoanRepaymentSchedule());

    }

    private boolean isACorporateLoan(String loanTypeName) {
        if (loanTypeName == null) {
            throw new LoanRestructuringException(
                    "loan type could not be ascertained. Loan type should be Corporate or Individual",
                    HttpStatus.NOT_ACCEPTABLE);
        }
        return loanTypeName.equalsIgnoreCase("CORPORATE");
    }

    private LoanModel getDisbursedLoan(UUID loanId) {
        return loanRepository.findByLoanIdAndStatus(loanId, LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanLiquidationException(
                        "Loan has not been disbursed and as such cannot be liquidated", HttpStatus.BAD_REQUEST));
    }

    private void validateOutstandingBalance(BigDecimal receivedOutstandingBal, BigDecimal systemCalcOutstandingBal) {

        if (receivedOutstandingBal.compareTo(systemCalcOutstandingBal) != 0) {
            throw new LoanRestructuringException("Incorrect outstanding balance. " +
                    "Kindly check the outstanding balance entered", HttpStatus.NOT_ACCEPTABLE);
        }
    }

    private RequestBodyWrapperDto buildLoanRequest(LoanRestructureRequestDto request, LoanModel loanModel) {
        RequestBodyWrapperDto requestWrapper = new RequestBodyWrapperDto();

        LoanDto loanDto = modelMapper.map(loanModel, LoanDto.class);
        loanDto.setDisburseAmount(null);
        loanDto.setInterestRate(request.getInterestRate());
        loanDto.setTenorPeriod(request.getTenorPeriod());
        loanDto.setTenorValue(request.getTenorValue());
        loanDto.setPrincipal(request.getNewPrincipal());
        loanDto.setRepaymentPattern(request.getRepaymentPattern());
        loanDto.setRepaymentFrequency(request.getRepaymentFrequency());
        loanDto.setRepaymentStartDate(request.getRepaymentStartDate());
        loanDto.setLoanRequestType(LoanRequestType.RESTRUCTURING);

        // Difference between total outstanding balance and the new principal value
        BigDecimal difference = request.getNewPrincipal().subtract(request.getOutstandingBalance());
        if (difference.compareTo(BigDecimal.ZERO) < 0) {
            throw new LoanRestructuringException("new principal cannot be less than total outstanding balance",
                    HttpStatus.BAD_REQUEST);
        } else if (difference.compareTo(BigDecimal.ZERO) == 0) {
            loanDto.setInitiateDisbursement(false);
        } else if (difference.compareTo(BigDecimal.ZERO) > 0) {
            loanDto.setDisburseAmount(roundBigDecimalAmount(difference));
        }

        requestWrapper.setLoan(loanDto);
        List<LoanAssetModel> loanAssetModels = loanAssetRepository.findAllByLoanIdAndIsRequestFalse(request.getLoanId());
        requestWrapper.setCollaterals(loanAssetModels);
        return requestWrapper;
    }

    public RestructuringLoanResponseDto buildRestructureLoanResponse(LoanModel existingLoan, String token) {
        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(existingLoan, token);
        RestructuringLoanResponseDto restructuringLoanResponseDto = new RestructuringLoanResponseDto();
        restructuringLoanResponseDto
                .setTotalOutstandingBalance(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());
        restructuringLoanResponseDto.setLoan(convertModelToDto(existingLoan));
        restructuringLoanResponseDto.setLoanAccount(existingLoan.getLoanAccount());
        restructuringLoanResponseDto.setLoanId(existingLoan.getLoanId());
        restructuringLoanResponseDto.setLoanStatus(existingLoan.getApplicationStage());
        restructuringLoanResponseDto.setProductName(existingLoan.getProductName());
        restructuringLoanResponseDto.setUpdatedOn(existingLoan.getLastModifiedDate());
        restructuringLoanResponseDto.setReviewedBy(existingLoan.getReviewedBy());
        restructuringLoanResponseDto.setLoanTypeId(existingLoan.getLoanTypeId());
        restructuringLoanResponseDto.setLoanTypeName(existingLoan.getLoanTypeName());
        restructuringLoanResponseDto.setCreatedBy(existingLoan.getCreatedBy());
        restructuringLoanResponseDto.setIsDraft(existingLoan.getIsLoanDraft());
        restructuringLoanResponseDto.setIsRecord(existingLoan.getIsLoanRecord());
        restructuringLoanResponseDto.setIsRequest(existingLoan.getIsLoanRequest());
        restructuringLoanResponseDto.setRecordStatus(existingLoan.getRequestStatus());

        return restructuringLoanResponseDto;
    }

    private void validateThatUserHasTheRightAuthority(UserProfileDto userProfileDto, boolean isARequest) {

        if (userProfileDto.getIs_superuser()) {
            return;
        }

        if (isARequest) {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(RESTRUCTURING_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        } else {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(REVIEW_RESTRUCTURING_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        }

        throw new LoanLiquidationException("Access denied: insufficient permissions for this operation",
                HttpStatus.FORBIDDEN);
    }

    private LoanRestructuring buildLoanRestructuringModel(LoanRestructureRequestDto request, UUID loanRequestId,
            UUID initialLoanId, UserProfileDto userProfileDto, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        LoanRequestModel loanRequestModel = loanRequestRepository
                .findByRequestIdAndStatus(loanRequestId, LoanStatus.PENDING_APPROVAL)
                .stream().findFirst()
                .orElseThrow(() -> new NotFoundException(
                        String.format("Loan request with requestId: %s is not found.", loanRequestId)));
        LoanModel oldLoanModel = loanRepository.findByLoanId(initialLoanId).orElseThrow(
                () -> new NotFoundException(String.format("Loan with loanId: %s is not found.", initialLoanId)));

        LoanRestructuring loanRestructuring = new LoanRestructuring();

        loanRestructuring.setCustomerName(loanRequestModel.getCustomerName());
        loanRestructuring.setCustomerId(loanRequestModel.getCustomerId());
        loanRestructuring.setAcctNo(loanRequestModel.getAcctNo());
        loanRestructuring.setBvn(loanRequestModel.getBvn());
        loanRestructuring.setLoanId(loanRequestModel.getLoanId());
        loanRestructuring.setLoanRequestId(loanRequestId);
        loanRestructuring.setInitiatorBranch(loanRequestModel.getInitiatorBranch());
        loanRestructuring.setReviewerComment(loanRequestModel.getReviewerComment());
        loanRestructuring.setOldPrincipal(oldLoanModel.getPrincipal());
        loanRestructuring.setNewPrincipal(loanRequestModel.getPrincipal());
        loanRestructuring.setOldTenorPeriod(oldLoanModel.getTenorPeriod());
        loanRestructuring.setNewTenorPeriod(loanRequestModel.getTenorPeriod());
        loanRestructuring.setOldInterestRate(oldLoanModel.getInterestRate());
        loanRestructuring.setNewInterestRate(loanRequestModel.getInterestRate());
        loanRestructuring.setOldTenorValue(oldLoanModel.getTenorValue());
        loanRestructuring.setNewTenorValue(loanRequestModel.getTenorValue());
        loanRestructuring.setStatus(RestructuringStatus.INITIATED);
        loanRestructuring.setTotalOutstandingBalance(request.getOutstandingBalance());
        loanRestructuring.setOldLoanId(initialLoanId);
        loanRestructuring.setDateCreated(getCurrentTimestamp());
        loanRestructuring
                .setCreatedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        loanRestructuring.setCreatedById(userProfileDto.getId());
        loanRestructuring.setTotalInterestAccrued(loanOutstandingBalanceDto.getTotalInterestAccrued());
        loanRestructuring.setTotalPenaltyAccrued(loanOutstandingBalanceDto.getTotalOutstandingPenalty());
        loanRestructuring.setTotalPrincipalOwed(loanOutstandingBalanceDto.getTotalPrincipalOwed());

        return loanRestructuring;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    private void processPayment(LoanRestructuring loanRestructuring, LoanModel oldLoan, LoanRequestModel newLoanRequest, String newLoanAccountNumber,
                                LoanCheckerRequestDto request, AuditMetaInfoDto auditMetaInfoDto) {

        BigDecimal totalPenalty = loanRestructuring.getTotalPenaltyAccrued();
        BigDecimal totalInterestAccrued = loanRestructuring.getTotalInterestAccrued();
        BigDecimal principalOwed = loanRestructuring.getTotalPrincipalOwed();
        String extraErrorMessage;

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(oldLoan.getProductId());

        try {

            postPaymentJournal(totalPenalty, totalInterestAccrued, principalOwed, oldLoan, newLoanRequest,  productResponseDto,
                    newLoanAccountNumber, auditMetaInfoDto);

        } catch (Exception ex) {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                    new Gson().toJson(request), "", LocalDateTime.now(),
                    "Approve-loan-restructuring", changedFields.toString(), CommonUtil.safeUUIDConverter(oldLoan.getLoanId()), "", "", httpServletRequest);
            log.error("LoanRestructuringService | Error paying loan restructuring outstanding balance for loan ID ["
                    + oldLoan.getLoanId() + "]", ex);
            extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
            throw new LoanRestructuringException(
                    String.format("Oops! We encountered an error while paying loan restructuring outstanding balance for this loan ID - %s", extraErrorMessage),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

    }




    private void postPaymentJournal( BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed,  LoanModel oldLoan, LoanRequestModel newLoanRequest,  ProductResponseDto productResponseDto,
                                     String newLoanAccountNumber, AuditMetaInfoDto auditMetaInfoDto) {

        try {
            TransactionJournalDto transactionJournalDto = buildCustomerJournalDto(totalPenalty, interestAccrued, principalOwed,
                    newLoanAccountNumber, oldLoan, newLoanRequest,  auditMetaInfoDto, productResponseDto);
            log.info("LoanRestructuringService | Processing loan restructuring outstanding payments for Approver branch [{}]",
                    oldLoan.getReviewerBranch());

            journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);

            log.info("LoanLiquidationService | processed loan restructuring journal posting successfully | {}", journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("LoanLiquidationService | Error processing loan restructuring journal posting", e);
            throw e;
        }
    }


    private TransactionJournalDto buildCustomerJournalDto(BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed, String newLoanAccountNumber,
                                                          LoanModel oldLoan, LoanRequestModel newLoanRequest, AuditMetaInfoDto auditMetaInfoDto,
                                                          ProductResponseDto productResponseDto) {

        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        BigDecimal totalDebitAmount = BigDecimal.ZERO;


        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {

            totalDebitAmount = totalDebitAmount.add(totalPenalty);

            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PenaltyRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional.get();

//            CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
//                    .debitAccountNumber(newLoanAccountNumber)
//                    .debitNarration(String.format("%s | Loan ID [%s]", AccountEventEnum.PenaltyRepayment, oldLoan.getLoanId()))
//                    .debitAmount(totalPenalty.doubleValue())
//                    .build();
//
//            debitEntries.add(debitEntry);

            //TODO: Verify from Bayo how this multiple credit thing works
            accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.PenaltyRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                            .creditAmount(roundBigDecimalAmount(totalPenalty))
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

//            repaidAmountsDto.setRepaidPenalty(totalPenalty);
        }

        if (interestAccrued.compareTo(BigDecimal.ZERO) > 0) {

            totalDebitAmount = totalDebitAmount.add(interestAccrued);
            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional.get();

//            CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
//                    .debitAccountNumber(newLoanAccountNumber)
//                    .debitNarration(String.format("%s | Loan ID [%s]", AccountEventEnum.InterestRepayment, oldLoan.getLoanId()))
//                    .debitAmount(interestAccrued.doubleValue())
//                    .build();
//
//            debitEntries.add(debitEntry);

            //TODO: Verify from Bayo how this multiple credit thing works
            accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.PenaltyRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                            .creditAmount(roundBigDecimalAmount(interestAccrued))
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

//            repaidAmountsDto.setRepaidInterest(interestAccrued);
        }

        if (principalOwed.compareTo(BigDecimal.ZERO) > 0) {
            totalDebitAmount = totalDebitAmount.add(principalOwed);

//            CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
//                    .debitAccountNumber(newLoanAccountNumber)
//                    .debitNarration(String.format("%s | Loan ID [%s]", AccountEventEnum.PrincipalRepayment, oldLoan.getLoanId()))
//                    .debitAmount(principalOwed.doubleValue())
//                    .build();
//
//            debitEntries.add(debitEntry);

            TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                    .creditAccountNumber(oldLoan.getLoanAccount())
                    .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.PrincipalRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                    .creditAmount(roundBigDecimalAmount(principalOwed))
                    .build();
            creditEntries.add(creditEntry);

//            repaidAmountsDto.setRepaidPrincipal(principalOwed);
        }


        auditMetaInfoDto.setDebitAccountLedgers(newLoanAccountNumber);

        String commaSeparatedCreditAccounts = creditEntries.stream()
                .map(TransactionJournalDto.CreditEntries::getCreditAccountNumber)
                .collect(Collectors.joining(","));

        auditMetaInfoDto.setCreditAccountLedgers(commaSeparatedCreditAccounts);


        TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                .debitAccountNumber(newLoanAccountNumber)
                .debitNarration(String.format("Loan Restructuring - Loan: %s - Loan Ref: %s", oldLoan.getProductName(), oldLoan.getLoanAccount()))
                .debitAmount(roundBigDecimalAmount(totalDebitAmount))
                .build();

        return TransactionJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(newLoanRequest.getCreatedBy())
                .approvedBy(newLoanRequest.getReviewedBy())
                .transactionCategory(TRANSACTION_CATEGORY)
                .loanContractId(oldLoan.getLoanId().toString())
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(newLoanRequest.getInitiatorBranch())
                .approvedByBranchCode(newLoanRequest.getReviewerBranch())
                .thirdPartySource(SYSTEM_NAME)
                .currencyCode(newLoanRequest.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .initiatedDate(getUTCDateTimeStamp())
                .valueDate(getUTCDateTimeStamp())
                .creditEntries(creditEntries)
                .debitEntries(List.of(debitEntry))
                .build();
    }


}
