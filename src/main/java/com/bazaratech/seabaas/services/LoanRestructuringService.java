package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.configs.PropConfigs;
import com.bazaratech.seabaas.corporate.services.CorporateLoanService;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.LoanCheckerRequestDto;
import com.bazaratech.seabaas.dto.request.LoanRestructureRequestDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.LoanLiquidationException;
import com.bazaratech.seabaas.exceptions.LoanRestructuringException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.CommonUtil.*;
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
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final ModelMapper modelMapper;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanActivityRepository loanActivityRepository;
    private final RetrieveProductDetails productDetails;
    private final PropConfigs propConfigs;
    ObjectMapper mapper = new ObjectMapper();
    public static final String POSTED_TAX_AMOUNT = "tax";
    public static final String POSTED_CHARGE_AMOUNT = "charge";
    private JournalResponseStatus journalResponseStatus;
    public static final String INTEREST_REPAYMENT = "Interest Repayment";
    public static final String PRINCIPAL_REPAYMENT = "Principal Repayment";
    public static final String RESTRUCTURING_REQUEST_AUTHORITY = "BOOK_LOAN_OR_LIQUIDATE_LOAN_OR_WRITE_OFF_LOAN";
    public static final String REVIEW_RESTRUCTURING_REQUEST_AUTHORITY = "AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS";
    Map<String, String> changedFields = new HashMap<>();

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto>requestLoanRestructuring(LoanRestructureRequestDto request,
                                                                               UserProfileDto userProfileDto,
                                                                              String token, HttpServletRequest httpServletRequest) {

        validateThatUserHasTheRightAuthority(userProfileDto, true);

        Optional<LoanRestructuring> LoanRestructureHistory = loanRestructuringRepository
                .findByOldLoanIdAndStatus(request.getLoanId(), RestructuringStatus.PENDING);
        if (LoanRestructureHistory.isPresent()) {
            throw new LoanRestructuringException("There is a pending restructure request on this loan",
                    HttpStatus.BAD_REQUEST);
        }

        LoanModel oldLoan = loanRepository.findByLoanIdAndStatus(request.getLoanId(), LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanRestructuringException("Loan has not been disbursed yet",
                        HttpStatus.BAD_REQUEST));

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan);

        validateOutstandingBalance(request.getOutstandingBalance(),
                loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());

        RequestBodyWrapperDto requestWrapper = buildLoanRequest(request);

        ResponseBodyWrapperDto<LoanResponseBodyDto> loanCreationResp;
        if (isACorporateLoan(oldLoan.getLoanTypeName())) {
            loanCreationResp = corporateLoanService.createLoanRequest(requestWrapper, token, httpServletRequest,
                    userProfileDto);
        } else {
            loanCreationResp = loanService.createLoan(requestWrapper, token, httpServletRequest, userProfileDto);
        }

        LoanRestructuring loanRestructuring = buildLoanRestructuringModel(request,
                loanCreationResp.getData().getRequestId(), request.getLoanId(), userProfileDto,
                loanOutstandingBalanceDto);
        loanRestructuringRepository.save(loanRestructuring);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfileDto, httpServletRequest,
                new Gson().toJson(request), "", LocalDateTime.now(), "Request-loan-restructure",
                changedFields.toString());

        return loanCreationResp;

    }

    public ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> fetchLoanRestructuringByLoanId(UUID loanId) {
        Optional<LoanRestructuring> loanRestructuring = loanRestructuringRepository.findByLoanId(loanId);
        List<LoanRestructureHistoryResponseDto> response = new ArrayList<>();
        if (loanRestructuring.isPresent()) {
            response = Collections
                    .singletonList(modelMapper.map(loanRestructuring, LoanRestructureHistoryResponseDto.class));
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);

    }

    public ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> fetchLoanRestructuringByRequestId(UUID loanRequestId) {
        Optional<LoanRestructuring> loanRestructuring = loanRestructuringRepository.findByLoanRequestId(loanRequestId);
        List<LoanRestructureHistoryResponseDto> response = new ArrayList<>();
        if (loanRestructuring.isPresent()) {
            response = Collections
                    .singletonList(modelMapper.map(loanRestructuring, LoanRestructureHistoryResponseDto.class));
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);

    }

    public ResponseBodyWrapperDto<RestructuringLoanResponseDto> retrieveLoanByLoanId(UUID loanId, String token,
            HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        LoanModel existingLoan = loanRepository.findByLoanIdAndStatus(loanId, LoanStatus.DISBURSED).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " has not been disbursed"));

        RestructuringLoanResponseDto restructuringLoanResponseDto = buildRestructureLoanResponse(existingLoan);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "",
                LocalDateTime.now(), "retrieve-by-loanId-for-restructuring", changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), restructuringLoanResponseDto);

    }

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto> reviewLoanRestructuring(UserProfileDto userProfileDto,
            LoanCheckerRequestDto request,
            String token, HttpServletRequest httpServletRequest, boolean byASuperUser) {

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
                .orElseThrow(
                        () -> new LoanRestructuringException("Loan cannot be restructured", HttpStatus.BAD_REQUEST));

        LoanModel oldLoan = loanRepository.findByLoanIdAndStatus(loanRestructuring.getOldLoanId(), LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanRestructuringException(
                        "Loan cannot be restructured. Kindly check loan status.", HttpStatus.BAD_REQUEST));

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan);

        if (loanOutstandingBalanceDto.getLoanRepaymentSchedule().isEmpty()) {
            throw new LoanRestructuringException("Loan has no repayment schedule", HttpStatus.NOT_ACCEPTABLE);
        }
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

        LoanResponseBodyDto loanResponse = setupRequestAndReviewRequest(loanRequestModel, userProfileDto, request,
                token, httpServletRequest, auditMetaInfoDto);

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

        if (request.getApprovalStatus().equals(LoanActivityState.APPROVED)) {

            processPayment(loanRestructuring, oldLoan, loanResponse.getLoanAccount(), token, userProfileDto,
                    httpServletRequest, request);

            // close old newLoan
            oldLoan.setStatus(LoanStatus.CLOSED_RESCHEDULED);
            oldLoan.setApplicationStage(LoanActivityState.CLOSED);
            loanRepository.save(oldLoan);

            loanRestructuring.setStatus(RestructuringStatus.APPROVED);
            loanRestructuring.setLoanId(loanResponse.getLoanId());

            persistLoanRepaymentSchedule(loanOutstandingBalanceDto);
        }

        loanRestructuringRepository.save(loanRestructuring);

        try {
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest,
                    mapper.writeValueAsString(loanResponse.getLoan()),mapper.writeValueAsString(loanRequestModel),
                    LocalDateTime.now(),"Loan restructuring review",changedFields.toString(), auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), auditMetaInfoDto.getLoanEntryInformation(), auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProduct());
        } catch (JsonProcessingException e) {
            log.info("LoanRestructuringService | reviewLoanRestructuring | Exception: {}", e.getLocalizedMessage());
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanRestructureReview(UUID loanRequestId, String token,
            HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        if (userProfile.getIs_superuser()) {
            LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
            checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
            checkerRequestDto.setRequestId(loanRequestId);
            checkerRequestDto.setApproverComment("Superuser approval");

            logLoanActivities(loanRequestId, "INITIATED",
                    "Individual loan restructuring initiated by " + userProfile.getFirstname(), userProfile, "REVIEW",
                    loanActivityRepository);

            return reviewLoanRestructuring(userProfile, checkerRequestDto, token, httpServletRequest, true);
        }

        fetchAndUpdateLoanRestructuringStatus(loanRequestId);

        return loanService.requestLoanReview(loanRequestId, token, httpServletRequest, userProfile);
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
            UserProfileDto userProfile,
            LoanCheckerRequestDto request,
            String token, HttpServletRequest httpServletRequest, AuditMetaInfoDto auditMetaInfoDto) {

        String branchCode = "HQ";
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
            return getLoanResponseBodyDto(updatedLoanRequest);
        }

        if (isACorporateLoan(loanRequestModel.getLoanTypeName())) {
            return corporateLoanService.initiateDisbursementAndApproval(loanRequestModel, userProfile, request,
                    httpServletRequest, token, propConfigs, auditMetaInfoDto);
        } else {
            return loanService.initiateDisbursementAndApproval(loanRequestModel, userProfile, request,
                    httpServletRequest, token, auditMetaInfoDto);
        }
    }

    private void persistLoanRepaymentSchedule(LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        for (LoanRepaymentScheduleModel model : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            for (OutstandingBalPaidPerScheduleDto obpps : loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList()) {
                if (model.getId().equals(obpps.getScheduleId())) {
                    model.setTotalAmountPaid(obpps.getTotalAmountPaid().doubleValue());
                    model.setInterestPaid(obpps.getInterestPaid().doubleValue());
                    model.setPrincipalPaid(obpps.getPrincipalPaid().doubleValue());
                    model.setPaymentStatus(obpps.getPaymentStatus());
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

    private RequestBodyWrapperDto buildLoanRequest(LoanRestructureRequestDto request) {
        RequestBodyWrapperDto requestWrapper = new RequestBodyWrapperDto();
        LoanDto loanDto = request.getLoan();

        loanDto.setPrincipal(request.getNewPrincipal());
        loanDto.setLoanRequestType(LoanRequestType.RESTRUCTURING);

        // Difference between total outstanding balance and the new principal value
        BigDecimal difference = request.getNewPrincipal().subtract(request.getOutstandingBalance());
        if (difference.compareTo(BigDecimal.ZERO) < 0) {
            throw new LoanRestructuringException("new principal cannot be less than total outstanding balance",
                    HttpStatus.BAD_REQUEST);
        } else if (difference.compareTo(BigDecimal.ZERO) == 0) {
            loanDto.setDisburseMethod(DisbursementMethodEnum.NO_DISBURSEMENT);
        } else if (difference.compareTo(BigDecimal.ZERO) > 0) {
            loanDto.setDisburseAmount(roundBigDecimalAmount(difference));
        }

        requestWrapper.setLoan(loanDto);
        requestWrapper.setCollateral(request.getCollateral());
        return requestWrapper;
    }

    public RestructuringLoanResponseDto buildRestructureLoanResponse(LoanModel existingLoan) {
        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(existingLoan);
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

    public RestructuringLoanResponseDto mapLoanModel(LoanModel loanModel) {

        return modelMapper.map(loanModel, RestructuringLoanResponseDto.class);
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
        loanRestructuring.setTotalPenaltyAccrued(loanOutstandingBalanceDto.getTotalPenalty());
        loanRestructuring.setTotalPrincipalOwed(loanOutstandingBalanceDto.getTotalPrincipalOwed());

        return loanRestructuring;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    private void processPayment(LoanRestructuring loanRestructuring, LoanModel oldLoan, String newLoanAccountNumber,
            String accessToken, UserProfileDto userProfileDto,
            HttpServletRequest httpServletRequest, LoanCheckerRequestDto request) {

        Double totalPenalty = loanRestructuring.getTotalPenaltyAccrued().doubleValue();
        Double totalInterestAccrued = loanRestructuring.getTotalInterestAccrued().doubleValue();
        Double principalOwed = loanRestructuring.getTotalPrincipalOwed().doubleValue();
        String extraErrorMessage;
        String postingProcessName = "";

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(oldLoan.getProductId());

        try {

            if (totalPenalty > 0.00) {
                postingProcessName = "total outstanding penalty";
                postPenaltyPaymentJournal(oldLoan, newLoanAccountNumber, totalPenalty, accessToken, productResponseDto);
            }

            if (totalInterestAccrued > 0.00) {
                postingProcessName = "total outstanding interest";
                postInterestPaymentJournal(oldLoan, newLoanAccountNumber, totalInterestAccrued, accessToken,
                        productResponseDto);
            }

            if (principalOwed > 0.00) {
                postingProcessName = "total outstanding principal";
                postPrincipalPaymentJournal(oldLoan, newLoanAccountNumber, principalOwed, accessToken,
                        productResponseDto);
            }

        } catch (Exception ex) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, accessToken, userProfileDto,
                    httpServletRequest, new Gson().toJson(request), "", LocalDateTime.now(),
                    "Approve-loan-restructuring", changedFields.toString());
            log.error("LoanRestructuringService | Error paying " + postingProcessName + " for loan ID ["
                    + oldLoan.getLoanId() + "]", ex);
            extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
            throw new LoanRestructuringException(
                    String.format("Oops! We encountered an error while paying %s for this loan ID - %s",
                            postingProcessName, extraErrorMessage),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

    }

    private void postInterestPaymentJournal(LoanModel oldLoan, String newLoanAccountNumber, Double amountPaid,
            String accessToken, ProductResponseDto productResponseDto) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();



        log.info(
                "LoanRestructuringService | Processing full loan liquidation interest payment for Approver branch [{}]",
                oldLoan.getReviewerBranch());

        try {
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration("Interest Payment | Loan ID [" + oldLoan.getLoanId() + "]")
                            .creditAmount(amountPaid)
                            .build();

                    creditEntries.add(creditEntry);
                }
            });


            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(newLoanAccountNumber)
                    .debitNarration("Interest Payment | Loan ID [" + oldLoan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(oldLoan.getCreatedBy())
                    .approvedBy(oldLoan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(oldLoan.getInitiatorBranch())
                    .approvedByBranchCode(oldLoan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(oldLoan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(creditEntries)
                    .debitEntries(List.of(debitEntries))
                    .build();

            journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("LoanRestructuringService | Interest payment journal posted | {}",
            journalResponseStatus.getJournal_response_body());

        } catch (Exception e) {
            log.error("LoanRestructuringService | Error processing interest payment | " + amountPaid + " ", e);
            throw e;
        }

    }

    private void postPrincipalPaymentJournal(LoanModel oldLoan, String newLoanAccountNumber, Double amountPaid,
            String accessToken, ProductResponseDto productResponseDto) {
        try {

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(newLoanAccountNumber)
                    .debitNarration("Principal Payment | Loan ID [" + oldLoan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CustomerJournalDto.CreditEntries creditEntry = CustomerJournalDto.CreditEntries.builder()
                    .creditAccountNumber(oldLoan.getLoanAccount())
                    .creditNarration("Principal Payment | Loan ID [" + oldLoan.getLoanId() + "]")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(oldLoan.getCreatedBy())
                    .approvedBy(oldLoan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(oldLoan.getInitiatorBranch())
                    .approvedByBranchCode(oldLoan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(oldLoan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntry))
                    .debitEntries(List.of(debitEntries))
                    .build();

            journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("LoanRestructuringService | principal payment journal posted | {}",
                    journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("LoanRestructuringService | Error processing principal payment | " + amountPaid + " ", e);
            throw e;
        }

    }

    private void postPenaltyPaymentJournal(LoanModel oldLoan, String newLoanAccountNumber, Double penalty,
            String accessToken, ProductResponseDto productResponseDto) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();

        try {

            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PenaltyRepayment);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration("Penalty Repayment | Loan ID [" + oldLoan.getLoanId() + "]")
                            .creditAmount(penalty)
                            .build();

                    creditEntries.add(creditEntry);
                }
            });


            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(newLoanAccountNumber)
                    .debitNarration("Penalty Repayment | Loan ID [" + oldLoan.getLoanId() + "]")
                    .debitAmount(penalty)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(oldLoan.getCreatedBy())
                    .approvedBy(oldLoan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(oldLoan.getInitiatorBranch())
                    .approvedByBranchCode(oldLoan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(oldLoan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(creditEntries)
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("LoanRestructuringService | Penalty accrual journal posted | {}", response);
        } catch (Exception e) {
            log.error("LoanRestructuringService | Error processing penalty accrual | " + penalty + " ", e);
            throw e;
        }
    }

}
