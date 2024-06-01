package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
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
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.constants.Constants.SYSTEM_NAME;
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
    public ResponseBodyWrapperDto<LoanResponseBodyDto>requestLoanRestructuring(LoanRestructureRequestDto request, UserProfileDto userProfileDto,
                                                                              String token, HttpServletRequest httpServletRequest) {

        validateThatUserHasTheRightAuthority(userProfileDto, true);

        Optional<LoanRestructuring> LoanRestructureHistory = loanRestructuringRepository.findByOldLoanIdAndStatus(request.getLoanId(), RestructuringStatus.PENDING);
        if (LoanRestructureHistory.isPresent()) {
            throw  new LoanRestructuringException("There is a pending restructure request on this loan", HttpStatus.BAD_REQUEST);
        }

        LoanModel  oldLoan = loanRepository.findByLoanIdAndStatus(request.getLoanId(), LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanRestructuringException("Loan has not been disbursed yet", HttpStatus.BAD_REQUEST));

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan);

        validateOutstandingBalance(request.getOutstandingBalance(), loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());

        RequestBodyWrapperDto requestWrapper =  buildLoanRequest(request);

        ResponseBodyWrapperDto<LoanResponseBodyDto> loanCreationResp = loanService.createLoan(requestWrapper, token, httpServletRequest, userProfileDto);


        LoanRestructuring loanRestructuring = buildLoanRestructuringModel(request ,loanCreationResp.getData().getRequestId(), request.getLoanId(),userProfileDto, loanOutstandingBalanceDto) ;
        loanRestructuringRepository.save(loanRestructuring);


        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(request)
                ,"", LocalDateTime.now(),"Request-loan-restructure",changedFields.toString());

        return loanCreationResp;

    }

    public ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> fetchLoanRestructuring(UUID loanId) {
        Optional<LoanRestructuring> loanRestructuring = loanRestructuringRepository.findByLoanId(loanId);
        List<LoanRestructureHistoryResponseDto> response = new ArrayList<>();
        if (loanRestructuring.isPresent()) {
            response = Collections.singletonList(modelMapper.map(loanRestructuring, LoanRestructureHistoryResponseDto.class));
        }

        return  new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);

    }

    public ResponseBodyWrapperDto<RestructuringLoanResponseDto> retrieveLoanByLoanId(UUID loanId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        LoanModel existingLoan = loanRepository.findByLoanIdAndStatus(loanId, LoanStatus.DISBURSED).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " has not been disbursed"));

        RestructuringLoanResponseDto restructuringLoanResponseDto = buildRestructureLoanResponse(existingLoan);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",LocalDateTime.now(),"retrieve-by-loanId-for-restructuring", changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), restructuringLoanResponseDto);

    }


    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto> reviewLoanRestructuring(UUID loanRequestId, UserProfileDto userProfileDto, LoanCheckerRequestDto request,
                                                                               String token, HttpServletRequest httpServletRequest) {


        validateThatUserHasTheRightAuthority(userProfileDto, false);
        LoanRestructuring loanRestructuring = loanRestructuringRepository.findByLoanRequestIdAndStatus(loanRequestId, RestructuringStatus.PENDING).orElseThrow(() ->
                new NotFoundException(String.format("There is no Pending restructure request for  request id: %s.", loanRequestId)));

        LoanRequestModel  loanRequestModel = loanRequestRepository.findByRequestIdAndStatus(loanRequestId, LoanStatus.PENDING_APPROVAL)
                .orElseThrow(() -> new LoanRestructuringException("Loan cannot be restructured", HttpStatus.BAD_REQUEST));

        LoanModel  oldLoan = loanRepository.findByLoanIdAndStatus(loanRestructuring.getOldLoanId(), LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanRestructuringException("Loan cannot be restructured. Kindly check loan status.", HttpStatus.BAD_REQUEST));

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan);


        if (loanOutstandingBalanceDto.getLoanRepaymentSchedule().isEmpty()) {
            throw new LoanRestructuringException("Loan has no repayment schedule", HttpStatus.NOT_ACCEPTABLE);
        }

        LoanResponseBodyDto loanResponse = setupRequestAndReviewRequest(loanRequestModel, userProfileDto, request,  token, httpServletRequest);

        if (loanResponse.getRequestId() == null) {
            throw new LoanRestructuringException("Loan cannot be restructured at this time.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        loanRestructuring.setReviewedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        loanRestructuring.setReviewedById(userProfileDto.getId());
        loanRestructuring.setLastModifiedById(userProfileDto.getId());
        loanRestructuring.setLastModifiedBy(loanRestructuring.getReviewedBy());
        loanRestructuring.setLastModifiedDate(getCurrentTimestamp());
        loanRestructuring.setStatus(RestructuringStatus.REJECTED);

        if (request.getApprovalStatus().equals(LoanActivityState.APPROVED)) {

            BigDecimal amountToBeDisbursed = loanRequestModel.getDisburseAmount() == null ? BigDecimal.ZERO : loanRequestModel.getDisburseAmount();

            if (amountToBeDisbursed.compareTo(BigDecimal.ZERO) > 0) {
                processPayment(loanRestructuring, oldLoan, token, userProfileDto, httpServletRequest, request, amountToBeDisbursed.doubleValue(), false);
            } else if (amountToBeDisbursed.compareTo(BigDecimal.ZERO) == 0) {
                processPayment(loanRestructuring, oldLoan, token, userProfileDto, httpServletRequest, request, amountToBeDisbursed.doubleValue(), true);
            }

            //close old newLoan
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
                    LocalDateTime.now(),"loan-review",changedFields.toString());
        } catch (JsonProcessingException e) {
            log.info("LoanRestructuringService | reviewLoanRestructuring | Exception: {}", e.getLocalizedMessage());
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanRestructureReview(UUID loanRequestId, String token,HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        if (userProfile.getIs_superuser()) {
            LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
            checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
            checkerRequestDto.setApproverComment("Superuser approval");

            logLoanActivities(new RequestBodyWrapperDto(), loanRequestId, LoanActivityState.IN_REVIEW, "Individual loan restructuring initiated by " + userProfile.getFirstname(), userProfile, "REVIEW");

            return reviewLoanRestructuring(loanRequestId, userProfile,  checkerRequestDto, token, httpServletRequest);
        }

        return loanService.requestLoanReview(loanRequestId, token, httpServletRequest, userProfile);
    }

    private LoanResponseBodyDto setupRequestAndReviewRequest(LoanRequestModel  loanRequestModel, UserProfileDto userProfile,
                                                             LoanCheckerRequestDto request,
                                                             String token, HttpServletRequest httpServletRequest) {

        String branchCode = "HQ";
        if (userProfile != null && userProfile.getBranch_code() != null){
            branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        assert userProfile != null;
        loanRequestModel.setReviewedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setReviewedById(userProfile.getId());
        loanRequestModel.setReviewedDate(getCurrentTimestamp());
        loanRequestModel.setReviewer(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setReviewerBranch(branchCode);

        return loanService.initiateDisbursementAndApproval(loanRequestModel, userProfile, request, httpServletRequest, token);
    }


    private void persistLoanRepaymentSchedule (LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        for (LoanRepaymentScheduleModel model : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            for(OutstandingBalPaidPerScheduleDto obpps : loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList()) {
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

    private LoanModel getDisbursedLoan(UUID loanId) {
        return loanRepository.findByLoanIdAndStatus(loanId, LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanLiquidationException("Loan has not been disbursed and as such cannot be liquidated", HttpStatus.BAD_REQUEST));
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

        //Difference between total outstanding balance and the new principal value
        BigDecimal difference = request.getNewPrincipal().subtract(request.getOutstandingBalance());
        if (difference.compareTo(BigDecimal.ZERO) < 0) {
            throw new LoanRestructuringException("new principal cannot be less than total outstanding balance", HttpStatus.BAD_REQUEST);
        } else if (difference.compareTo(BigDecimal.ZERO) == 0) {
            loanDto.setDisburseMethod(DisbursementMethodEnum.NO_DISBURSEMENT);
        } else if (difference.compareTo(BigDecimal.ZERO) > 0) {
            loanDto.setDisburseAmount(roundBigDecimalAmount(difference));
        }

        requestWrapper.setLoan(loanDto);
        requestWrapper.setCollateral(request.getCollateral());
        return requestWrapper;
    }

    public  RestructuringLoanResponseDto buildRestructureLoanResponse(LoanModel existingLoan) {
        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(existingLoan);
        RestructuringLoanResponseDto restructuringLoanResponseDto = new RestructuringLoanResponseDto();
        restructuringLoanResponseDto.setTotalOutstandingBalance(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());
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

        throw new LoanLiquidationException("Access denied: insufficient permissions for this operation", HttpStatus.FORBIDDEN);
    }

    private LoanRestructuring buildLoanRestructuringModel(LoanRestructureRequestDto request, UUID loanRequestId, UUID initialLoanId, UserProfileDto userProfileDto, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        LoanRequestModel loanRequestModel = loanRequestRepository.findByRequestIdAndStatus(loanRequestId, LoanStatus.PENDING_APPROVAL).orElseThrow(() -> new NotFoundException(String.format("Loan request with requestId: %s is not found.", loanRequestId)));
        LoanModel oldLoanModel = loanRepository.findByLoanId(initialLoanId).orElseThrow(() -> new NotFoundException(String.format("Loan with loanId: %s is not found.", initialLoanId)));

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
        loanRestructuring.setStatus(RestructuringStatus.PENDING);
        loanRestructuring.setTotalOutstandingBalance(request.getOutstandingBalance());
        loanRestructuring.setOldLoanId(initialLoanId);
        loanRestructuring.setDateCreated(getCurrentTimestamp());
        loanRestructuring.setCreatedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        loanRestructuring.setCreatedById(userProfileDto.getId());
        loanRestructuring.setTotalInterestAccrued(loanOutstandingBalanceDto.getTotalInterestAccrued());
        loanRestructuring.setTotalPenaltyAccrued(loanOutstandingBalanceDto.getTotalPenalty());

        return loanRestructuring;
    }


    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    @Async
    protected void logLoanActivities(RequestBodyWrapperDto request, UUID loanId, LoanActivityState state, String method, UserProfileDto user, String nextAction) {

        LoanActivityModel loanActivityModel = new LoanActivityModel();
        loanActivityModel.setCreatedBy(user.getEmail());
        loanActivityModel.setLoanId(loanId);
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction(state);
        loanActivityModel.setNextAction(nextAction);
        loanActivityModel.setCreatedById(user.getId());
        loanActivityModel.setLastModifiedBy(user.getUsername());
        loanActivityModel.setLastModifiedById(user.getId());
        loanActivityModel.setLastModifiedDate(getCurrentTimestamp());
        loanActivityModel.setCommentText(method);
        loanActivityModel.setTenantId(user.getTenant_id());

        loanActivityRepository.save(loanActivityModel);
        //}
    }

    private void processPayment(LoanRestructuring loanRestructuring, LoanModel loan, String accessToken, UserProfileDto userProfileDto,
                                HttpServletRequest httpServletRequest, LoanCheckerRequestDto request, Double amountToBeDisbursed, boolean processInterestAndPenaltyOnly) {

        Double totalPenalty = loanRestructuring.getTotalPenaltyAccrued().doubleValue();
        Double totalInterestAccrued = loanRestructuring.getTotalInterestAccrued().doubleValue();

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                AccountEventEnum.Disbursement);

        String disburseAccountNumber = accountingEntry.getDebitLedger().getAccountNumber();

        String extraErrorMessage ;
        String postingProcessName = "";

        if (processInterestAndPenaltyOnly) {
            try {

                if (totalPenalty > 0) {
                    postingProcessName = "total outstanding penalty";
                    postPenaltyPaymentJournal(loan, totalPenalty, accessToken, productResponseDto, disburseAccountNumber);
                }

                if (totalInterestAccrued > 0.00) {
                    postingProcessName = "total outstanding interest";
                    postInterestPaymentJournal(loan, totalInterestAccrued, accessToken, productResponseDto, disburseAccountNumber);
                }

            } catch (Exception ex) {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,accessToken,userProfileDto,httpServletRequest, new Gson().toJson(request)
                        ,"",LocalDateTime.now(),"Approve-loan-restructuring",changedFields.toString());
                log.error("LoanRestructuringService | Error paying " + postingProcessName + " for loan ID ["
                        + loan.getLoanId() + "]", ex);
                extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
                throw new LoanRestructuringException(String.format("Oops! We encountered an error while paying %s for this loan ID - %s", postingProcessName,  extraErrorMessage), HttpStatus.INTERNAL_SERVER_ERROR);
            }
        } else {
            try {

                if (totalPenalty > 0) {
                    postingProcessName = "total outstanding penalty";
                    postPenaltyPaymentJournal(loan, totalPenalty, accessToken, productResponseDto, disburseAccountNumber);
                }

                if (totalInterestAccrued > 0.00) {
                    postingProcessName = "total outstanding interest";
                    postInterestPaymentJournal(loan, totalInterestAccrued, accessToken, productResponseDto, disburseAccountNumber);
                }

//                if (amountToBeDisbursed > 0.00) {
//                    postingProcessName = "total outstanding principal";
//                    postPrincialPaymentJournal(loan, amountToBeDisbursed, accessToken, productResponseDto, disburseAccountNumber);
//                }

            } catch (Exception ex) {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,accessToken,userProfileDto,httpServletRequest, new Gson().toJson(request)
                        ,"",LocalDateTime.now(),"Approve-loan-restructuring",changedFields.toString());
                log.error("LoanRestructuringService | Error paying " + postingProcessName + " for loan ID ["
                        + loan.getLoanId() + "]", ex);
                extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
                throw new LoanRestructuringException(String.format("Oops! We encountered an error while paying %s for this loan ID - %s", postingProcessName,  extraErrorMessage), HttpStatus.INTERNAL_SERVER_ERROR);
            }
        }
    }



    private void postInterestPaymentJournal(LoanModel loan, Double amountPaid, String accessToken, ProductResponseDto productResponseDto, String disburseAccountNumber) {

        log.info("LoanRestructuringService | Processing full loan liquidation interest payment for Approver branch [{}]",
                loan.getReviewerBranch());

        try {
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(disburseAccountNumber)
                    .debitNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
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

    private void postPrincialPaymentJournal(LoanModel loan, Double amountPaid, String accessToken, ProductResponseDto productResponseDto, String disburseAccountNumber) {
        try {
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PrincipalRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(disburseAccountNumber)
                    .debitNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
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


    private void postPenaltyPaymentJournal(LoanModel loan, Double penalty, String accessToken, ProductResponseDto productResponseDto, String disburseAccountNumber) {

        try {

            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PenaltyRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(disburseAccountNumber)
                    .debitNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(penalty)
                    .build();

            CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(penalty)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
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
