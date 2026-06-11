package co.peerless.seabaas.services;

import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.*;
import co.peerless.seabaas.dto.request.LoanLiquidationRequestDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.*;
import co.peerless.seabaas.exceptions.AccountOperationException;
import co.peerless.seabaas.exceptions.LoanLiquidationException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.getCurrentUserToken;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY_SYSTEM;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

/**
 * Service class responsible for processing loan liquidation (repayment).
 * <p>
 * This service is responsible for handling the repayment or liquidation of loans. It processes the
 * repayment amount, updates the loan balance, manages any applicable late fees or penalties, and
 * updates the loan status accordingly.
 * </p>
 **/
@Service
@RequiredArgsConstructor
// @Slf4j
public class LoanLiquidationService {
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepaymentScheduleServiceV1 loanRepaymentScheduleService;
    private final AccountRetrieverClient accountRetrieverClient;
    private final LoanLiquidationRepository loanLiquidationRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanActivityRepository loanActivityRepository;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    public static final String LIQUIDATION_REQUEST_AUTHORITY = "BOOK_LOAN_OR_LIQUIDATE_LOAN_OR_WRITE_OFF_LOAN";
    public static final String REVIEW_LIQUIDATION_REQUEST_AUTHORITY = "AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS";
    private final ModelMapper modelMapper;
    private JournalResponseStatus journalResponseStatus;
    private final CommonUtil commonUtil;
    private static final String FULL_LOAN_OVERDRAWING =  "Full loan overdrawing";
    private static final String FULL_LOAN_LIQUIDATION = "Full loan liquidation";
    @Autowired
    private LoggerUtil log;
    private final CamsService camsService;
    private final EmailNotificationService emailNotificationService;

    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public ResponseBodyWrapperDto<String> requestFullLoanLiquidation(
            LoanLiquidationRequestDto loanLiquidationRequestDto) {
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        LoanModel loan = null;

        try {

            validateThatUserHasTheRightAuthority(userProfileDto, true);
            validatePendingApproval(loanLiquidationRequestDto,
                    loanLiquidationRequestDto.getIsOverdraw() ? LiquidationEvent.OVERDRAW_LIQUIDATION : LiquidationEvent.FULL_LIQUIDATION);

            loan = getDisbursedLoan(loanLiquidationRequestDto.getLoanId());
            // modification for loan moratorium
            if (loan.getIsMoratoriumReq()) {
                if (loan.getMoratoriumType() == null) {
                    loan.setMoratoriumType(MoratoriumTypeEnum.Principal_and_interest);
                }
            }

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan,
                    true);

            validateOutstandingBalance(loanOutstandingBalanceDto);

            validateThatPrepaymentAmountIsValid(loanLiquidationRequestDto.getPrepaymentAmount(),
                    loanOutstandingBalanceDto.getTotalOutstandingAmountOwed(), LiquidationEvent.FULL_LIQUIDATION);

            if(!Boolean.TRUE.equals(loanLiquidationRequestDto.getIsOverdraw())){
                // Validate that customer can pay off total Outstanding Amount
                validateThatCustomerCanLiquidateLoan(loan, loanOutstandingBalanceDto,
                        loanLiquidationRequestDto.getPrepaymentAmount());
            }
            LoanRequestModel loanRequestModel = buildAndPersistLoanRequestModel(loan, userProfileDto,
                    loanLiquidationRequestDto.getIsOverdraw() ? LoanRequestType.OVERDRAW_LIQUIDATION : LoanRequestType.FULL_LIQUIDATION);

            LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanOutstandingBalanceDto,
                    userProfileDto, loanLiquidationRequestDto,
                    loanLiquidationRequestDto.getIsOverdraw() ? LiquidationEvent.OVERDRAW_LIQUIDATION : LiquidationEvent.FULL_LIQUIDATION,
                    loanRequestModel.getRequestId());
            loanLiquidationRepository.save(liquidationModel);

            if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {

                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setRequestId(liquidationModel.getLoanRequestId());

                return automaticallyApproveLoanLiquidation(requestReviewDto,loanLiquidationRequestDto.getIsOverdraw() ?
                        LiquidationEvent.OVERDRAW_LIQUIDATION : LiquidationEvent.FULL_LIQUIDATION);
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Request full loan liquidation", "", "", "", loan.getLoanId().toString(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), loanLiquidationRequestDto.getIsOverdraw() ? "FULL OVERDRAWING REQUEST": "FULL LOAN LIQUIDATION REQUEST",
                    loanLiquidationRequestDto.getIsOverdraw() ?"Full overdrawing request initiated by ": "Full loan liquidation request initiated by "+ userProfileDto.getFirstname(), userProfileDto,
                    "REVIEW", loanActivityRepository);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(),
                    loanLiquidationRequestDto.getIsOverdraw() ? "Loan overdrawing request created Successfully": "Loan Liquidation request created Successfully");
        } catch (Exception ex) {

            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        loanLiquidationRequestDto.getIsOverdraw() ? "Request full loan overdraw": "Request full loan liquidation", "", "", "",
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanLiquidationService | RequestFullLoanLiquidation : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }
            throw ex;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public ResponseBodyWrapperDto<String> requestPartialLoanLiquidation(
            LoanLiquidationRequestDto loanLiquidationRequestDto) {

        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        LoanModel loan = null;

        try {

            validateThatUserHasTheRightAuthority(userProfileDto, true);
            validatePendingApproval(loanLiquidationRequestDto, LiquidationEvent.PARTIAL_LIQUIDATION);

            loan = getDisbursedLoan(loanLiquidationRequestDto.getLoanId());
            // modification for loan moratorium
            if (loan.getIsMoratoriumReq()) {
                if (loan.getMoratoriumType() == null) {
                    loan.setMoratoriumType(MoratoriumTypeEnum.Principal_and_interest);
                }
            }

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan,
                    true);

            validateOutstandingBalance(loanOutstandingBalanceDto);

            validateThatPrepaymentAmountIsValid(loanLiquidationRequestDto.getPrepaymentAmount(),
                    loanOutstandingBalanceDto.getTotalOutstandingAmountOwed(), LiquidationEvent.PARTIAL_LIQUIDATION);


            // Validate that customer can pay off total Outstanding Amount
            validateThatCustomerCanLiquidateLoan(loan, loanOutstandingBalanceDto,
                    loanLiquidationRequestDto.getPrepaymentAmount());

            if (PartialLiquidationAllocationType.INTEREST_OUTSTANDING_ONLY.equals(loanLiquidationRequestDto.getAllocationType())){
//                List<LoanRepaymentScheduleModel> repaymentScheduleModels =
//                        loanRepaymentScheduleRepository
//                                .findAllDueAndUnpaidScheduleWithInterestAccruedByLoanId(loan.getLoanId())
//                                .orElseThrow(() ->
//                                        new LoanLiquidationException("Interest Liquidation cannot happen as there are no accrued interest on this loan.",
//                                                HttpStatus.BAD_REQUEST));

                BigDecimal totalPenaltyAndInterestOutstanding = defaultIfNull(loanOutstandingBalanceDto.getTotalOutstandingPenalty())
                        .add(defaultIfNull(loanOutstandingBalanceDto.getTotalInterestAccrued()));
                validateInterestOnlyLiquidationAmount(totalPenaltyAndInterestOutstanding, loanLiquidationRequestDto.getPrepaymentAmount());
            }

            LoanRequestModel loanRequestModel = buildAndPersistLoanRequestModel(loan, userProfileDto,
                    LoanRequestType.PARTIAL_LIQUIDATION);

            LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanOutstandingBalanceDto,
                    userProfileDto, loanLiquidationRequestDto,
                    LiquidationEvent.PARTIAL_LIQUIDATION, loanRequestModel.getRequestId());
            loanLiquidationRepository.save(liquidationModel);

            if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setRequestId(liquidationModel.getLoanRequestId());

                return automaticallyApproveLoanLiquidation(requestReviewDto, LiquidationEvent.PARTIAL_LIQUIDATION);
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Request partial loan liquidation", "", "", "", loan.getLoanAccount(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), "PARTIAL LOAN LIQUIDATION REQUEST",
                    "Partial loan liquidation request initiated by " + userProfileDto.getFirstname(), userProfileDto,
                    "REVIEW", loanActivityRepository);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(),
                    "Loan Liquidation request created Successfully");
        } catch (Exception ex) {
            try {

                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Request partial loan liquidation", "", "", "",
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanLiquidationService | RequestPartialLoanLiquidation : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw ex;
        }
    }


    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public ResponseBodyWrapperDto<String> reviewFullLoanLiquidation(RequestReviewDto requestReviewDto) {

        LoanModel loan = null;
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        try {

            validateThatUserHasTheRightAuthority(userProfileDto, false);
            String responseMessage = "";
            String loanActivityState = "";
            String loanActivityComment = "";
            String loanActivityNextAction = "";
            LoanLiquidationModel loanLiquidationModel = getLoanLiquidationModel(requestReviewDto.getRequestId());

            loan = getDisbursedLoan(loanLiquidationModel.getLoanId());
            // modification for loan moratorium
            if (loan.getIsMoratoriumReq()) {
                if (loan.getMoratoriumType() == null) {
                    loan.setMoratoriumType(MoratoriumTypeEnum.Principal_and_interest);
                }
            }

            loanLiquidationModel
                    .setReviewedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
            loanLiquidationModel.setReviewedByUserId(userProfileDto.getId());
            loanLiquidationModel.setDateReviewed(LocalDateTime.now());

            if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.REJECTED)) {
                log.info("LoanLiquidationService | ReviewFullLoanLiquidation :rejecting full loan liquidation");

                loanLiquidationModel.setStatus(LiquidationStatus.DECLINED);
                loanLiquidationRepository.save(loanLiquidationModel);
                updateAndStoreLoanRequest(loanLiquidationModel.getLoanRequestId(), LoanStatus.CLOSED_REJECTED,
                        LoanActivityState.IN_ISSUE, userProfileDto);
                responseMessage = loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ? "Full Loan Overdrawing request rejected.": "Full Loan Prepayment request rejected.";
                loanActivityState = loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ? "REJECTED FULL LOAN OVERDRAWING": "REJECTED FULL LOAN LIQUIDATION";
                loanActivityComment = loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ? "Rejected full loan overdraw by ": "Rejected full loan liquidation by ";
                loanActivityNextAction = "PERFORMING";

            } else if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.APPROVED)) {
//                log.info("LoanLiquidationService | ReviewFullLoanLiquidation : Approving full loan liquidation");

                log.info("LoanLiquidationService | ReviewFullLoanLiquidation : Approving {}", loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ?
                        LiquidationEvent.OVERDRAW_LIQUIDATION: LiquidationEvent.FULL_LIQUIDATION);

                LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan,
                        true);
                validateThatCustomerCanLiquidateLoan(
                        loan,
                        loanOutstandingBalanceDto,
                        loanLiquidationModel.getPrepaymentAmount()
                );

                RepaidAmountsDto repaidAmountsDto = processPayment(loanOutstandingBalanceDto, loan, false,
                        loanLiquidationModel, auditMetaInfoDto,loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION
                                ? FULL_LOAN_OVERDRAWING : FULL_LOAN_LIQUIDATION);

                persistLoanRepaymentScheduleForFullLiquidation(loanOutstandingBalanceDto);

                loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
                loanLiquidationModel.setTotalPaidPrincipal(repaidAmountsDto.getRepaidPrincipal());
                loanLiquidationModel.setTotalPaidPenalty(repaidAmountsDto.getRepaidPenalty());
                loanLiquidationModel.setTotalPaidInterest(repaidAmountsDto.getRepaidInterest());



                commonUtil.closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());
                loan.setStatus(LoanStatus.CLOSED_PAID_OFF);
                loan.setApplicationStage(LoanActivityState.CLOSED);
                loan.setLoanRequestType(loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION
                        ? LoanRequestType.OVERDRAW_LIQUIDATION: LoanRequestType.FULL_LIQUIDATION);

                loanRepository.save(loan);
                updateAndStoreLoanRequest(loanLiquidationModel.getLoanRequestId(), LoanStatus.APPROVED,
                        LoanActivityState.APPROVED, userProfileDto);
                responseMessage = loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ? "Overdraw Loan Prepayment request approved":
                        "Full Loan Prepayment request approved";
                loanActivityState =  loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ?
                        "APPROVED OVERDRAW LOAN LIQUIDATION": "APPROVED FULL LOAN LIQUIDATION";
                loanActivityComment =loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ?
            "Approved overdraw loan liquidation by ": "Approved full loan liquidation by ";
                loanActivityNextAction = "CLOSED_PAID_OFF";

                sendLoanLiquidationApprovalNotification(loan, repaidAmountsDto, BigDecimal.ZERO,
                        LiquidationEvent.FULL_LIQUIDATION, List.of());
            }

            loanLiquidationRepository.save(loanLiquidationModel);

//            log.info(
//                    "LoanLiquidationService | ReviewFullLoanLiquidation : Loan liquidation review successfully processed");
            log.info("LoanLiquidationService | ReviewFullLoanLiquidation : {} review successfully processed", loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ?
                    LiquidationEvent.OVERDRAW_LIQUIDATION : LiquidationEvent.FULL_LIQUIDATION);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    loanLiquidationModel.getLiquidationEvent() == LiquidationEvent.OVERDRAW_LIQUIDATION ? "Review overdraw liquidation":"Review full loan liquidation", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loan.getLoanAccount(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), loanActivityState,
                    loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction,
                    loanActivityRepository);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseMessage);
        } catch (Exception ex) {
            log.info(
                    "LoanLiquidationService | ReviewFullLoanLiquidation : Loan liquidation review failed | error message : {}",
                    ex.getMessage(), ex);
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Review full loan liquidation", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanLiquidationService | ReviewFullLoanLiquidation : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw ex;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public ResponseBodyWrapperDto<String> reviewPartialLoanLiquidation(RequestReviewDto requestReviewDto) {

        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        LoanModel loan = null;

        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        try {

            String responseMessage = "";
            validateThatUserHasTheRightAuthority(userProfileDto, false);
            String loanActivityState = "";
            String loanActivityComment = "";
            String loanActivityNextAction = "";
            LoanLiquidationModel loanLiquidationModel = getLoanLiquidationModel(requestReviewDto.getRequestId());

            loan = getDisbursedLoan(loanLiquidationModel.getLoanId());
            // modification for loan moratorium
            if (loan.getIsMoratoriumReq()) {
                if (loan.getMoratoriumType() == null) {
                    loan.setMoratoriumType(MoratoriumTypeEnum.Principal_and_interest);
                }
            }

            loanLiquidationModel
                    .setReviewedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
            loanLiquidationModel.setReviewedByUserId(userProfileDto.getId());
            loanLiquidationModel.setDateReviewed(LocalDateTime.now());

            if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.REJECTED)) {

                responseMessage = handlePartLiquidationRejectedRequest(loanLiquidationModel, userProfileDto);

                loanActivityState = "REJECTED PARTIAL LOAN LIQUIDATION";
                loanActivityComment = "Rejected partial loan liquidation by ";
                loanActivityNextAction = "PERFORMING";

            } else if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.APPROVED)) {
                LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan,
                        true);
                validateThatCustomerCanLiquidateLoan(
                        loan,
                        loanOutstandingBalanceDto,
                        loanLiquidationModel.getPrepaymentAmount()
                );


                PartialLiquidationResult result = handlePartLiquidationApprovedRequest(loanLiquidationModel, loan, userProfileDto,
                                auditMetaInfoDto, loanOutstandingBalanceDto);

                responseMessage = result.getResponseMessage();

                sendLoanLiquidationApprovalNotification(loan, result.getRepaidAmounts(), result.getRemainingOutstandingBalance(),
                        LiquidationEvent.PARTIAL_LIQUIDATION, result.getRepaymentSchedule());

                loanActivityState = "APPROVED PARTIAL LOAN LIQUIDATION";
                loanActivityComment = "Approved partial loan liquidation by ";
                loanActivityNextAction = "PERFORMING";
            }

            loanLiquidationRepository.save(loanLiquidationModel);

            log.info(
                    "LoanLiquidationService | ReviewPartialLoanLiquidation : Partial Loan liquidation review successfully processed");
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Review partial loan liquidation", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loan.getLoanAccount(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), loanActivityState,
                    loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction,
                    loanActivityRepository);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseMessage);
        } catch (Exception ex) {
            log.info("LoanLiquidationService | ReviewPartialLoanLiquidation : Partial Loan liquidation review failed");
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Review partial loan liquidation", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanLiquidationService | ReviewPartialLoanLiquidation : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw ex;
        }

    }

    public ResponseBodyWrapperDto<Page<LoanLiquidationModel>> fetchAllLoanLiquidationRequest(int page, int size) {

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),
                loanLiquidationRepository.findAll(CommonUtil.pageable(page, size)));
    }

    public ResponseBodyWrapperDto<LoanLiquidationModel> fetchLiquidationByRequestId(UUID requestId) {

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), getLoanLiquidationModel(requestId));
    }

    public ResponseBodyWrapperDto<LoanOutstandingBalanceDto> fetchLoanOutstandingBalance(UUID loanId) {

        String token = getCurrentUserToken();
        LoanModel loan = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new LoanLiquidationException("Loan with loan id: " + loanId + "does not exist",
                        HttpStatus.BAD_REQUEST));

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(),
                loanOutstandingBalanceCalculator.calculate(loan, true));
    }



    private PartialLiquidationResult handlePartLiquidationApprovedRequest(LoanLiquidationModel loanLiquidationModel, LoanModel loan,
                                                                          UserProfileDto userProfileDto, AuditMetaInfoDto auditMetaInfoDto,
                                                                          LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        log.info("LoanLiquidationService | ReviewPartialLoanLiquidation : Approving partial loan liquidation");

        PartialLiquidationAllocationType allocationType = loanLiquidationModel.getAllocationType() == null
                ? PartialLiquidationAllocationType.DEFAULT_ORDERED
                : loanLiquidationModel.getAllocationType();
        LocalDate businessDate = CommonUtil.businessDate(camsService);

        // Populate split columns for legacy schedules that have penalty but no split recorded.
        // Runs on every liquidation before payment allocation so all three handlers see correct values.
        List<LoanRepaymentScheduleModel> schedulesNeedingBackfill = new ArrayList<>();
        for (LoanRepaymentScheduleModel s : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            if (defaultIfNull(s.getPenalty()).compareTo(BigDecimal.ZERO) > 0
                    && defaultIfNull(s.getPenaltyOnPrincipal()).compareTo(BigDecimal.ZERO) == 0
                    && defaultIfNull(s.getPenaltyOnInterest()).compareTo(BigDecimal.ZERO) == 0) {
                backfillPenaltySplit(s);
                schedulesNeedingBackfill.add(s);
            }
        }
        if (!schedulesNeedingBackfill.isEmpty()) {
            loanRepaymentScheduleRepository.saveAll(schedulesNeedingBackfill);
        }

        return switch (allocationType) {
            case DEFAULT_ORDERED -> handleDefaultOrderedPartialLiquidationApproved(
                    loanLiquidationModel, loan, userProfileDto, auditMetaInfoDto, loanOutstandingBalanceDto, businessDate);
            case PRINCIPAL_OUTSTANDING_ONLY -> handlePrincipalOutstandingOnlyPartialLiquidationApproved(
                    loanLiquidationModel, loan, userProfileDto, auditMetaInfoDto, loanOutstandingBalanceDto, businessDate);
            case INTEREST_OUTSTANDING_ONLY -> handleInterestOutstandingOnlyPartialLiquidationApproved(
                    loanLiquidationModel, loan, userProfileDto, auditMetaInfoDto, loanOutstandingBalanceDto, businessDate);
        };
    }

    private PartialLiquidationResult handleDefaultOrderedPartialLiquidationApproved(LoanLiquidationModel loanLiquidationModel,
                                                                                    LoanModel loan,
                                                                                    UserProfileDto userProfileDto,
                                                                                    AuditMetaInfoDto auditMetaInfoDto,
                                                                                    LoanOutstandingBalanceDto loanOutstandingBalanceDto,
                                                                                    LocalDate businessDate) {
        RepaidAmountsDto repaidAmountsDto;
        List<LoanRepaymentScheduleDto> notificationSchedule = List.of();
        BigDecimal remainingOutstandingBal = loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()
                .subtract(loanLiquidationModel.getPrepaymentAmount());
        if (loanLiquidationModel.getPrepaymentAmount().compareTo(loanOutstandingBalanceDto.getPastDueObligationAmount()) <= 0) {
            //Process normal repayment and don't regenerate repayment schedule
            repaidAmountsDto = processPayment(loanOutstandingBalanceDto, loan, true,
                    loanLiquidationModel, auditMetaInfoDto, "Partial loan liquidation");
            updatePDORepaymentScheduleWithPaidAmounts(loanOutstandingBalanceDto.getLoanRepaymentSchedule(), repaidAmountsDto, businessDate);
            notificationSchedule = buildNotificationScheduleFromModels(loanOutstandingBalanceDto.getLoanRepaymentSchedule());
            //If the partial liquidation fully liquidates the loan
            if (remainingOutstandingBal.compareTo(BigDecimal.ZERO) == 0) {
                persistLoanRepaymentSchedule(loanOutstandingBalanceDto);
            }

        } else {
            repaidAmountsDto = processPayment(loanOutstandingBalanceDto, loan, true,
                    loanLiquidationModel, auditMetaInfoDto, "Partial loan liquidation");

            //If it is not principal repayment
            if (!loanLiquidationModel.getIsPrincipalRepayment()) {
                updatePDORepaymentScheduleWithPaidAmounts(loanOutstandingBalanceDto.getLoanRepaymentSchedule(), repaidAmountsDto, businessDate);
            }

            // Get a copy of LoanModel for generating repayment schedule
            LoanModel loanCopy = new LoanModel();
            modelMapper.map(loan, loanCopy);
            BigDecimal newPrincipalAmount = loanLiquidationModel.getIsPrincipalRepayment() ?
                    (loanOutstandingBalanceDto.getTotalPrincipalOwed().subtract(loanLiquidationModel.getPrepaymentAmount())) : remainingOutstandingBal;

            loanCopy.setPrincipal(roundBigDecimalAmount(newPrincipalAmount));
            // This is the number of repayments that are not yet due
            loanCopy.setTenorValue(loanOutstandingBalanceDto.getRemainingRepaymentPeriods());
            loanCopy.setEquityContributionRequired(false);
            loanCopy.setEquityContribution(null);
            loanCopy.setRepaymentStartDate(loanOutstandingBalanceDto.getLastDueDate());
            loanCopy.setLoanRequestType(LoanRequestType.PARTIAL_LIQUIDATION);

            //In case the partial liquidation fully liquidates the loan
            if (remainingOutstandingBal.compareTo(BigDecimal.ZERO) == 0) {
                persistLoanRepaymentSchedule(loanOutstandingBalanceDto);
                closeOffLoan(loan,LoanRequestType.PARTIAL_LIQUIDATION);
                notificationSchedule = buildNotificationScheduleFromModels(loanOutstandingBalanceDto.getLoanRepaymentSchedule());

            } else if (loanCopy.getTenorValue() > 0) {
                log.info("LoanLiquidationService | ReviewPartialLoanLiquidation:  Generating repayment schedule ");
                notificationSchedule = loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanCopy, false, true, true,
                        loanLiquidationModel.getIsPrincipalRepayment(), BigDecimal.ZERO);
            }

        }

        loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
        loanLiquidationModel.setTotalPaidPrincipal(repaidAmountsDto.getRepaidPrincipal());
        loanLiquidationModel.setTotalPaidPenalty(repaidAmountsDto.getRepaidPenalty());
        loanLiquidationModel.setTotalPaidInterest(repaidAmountsDto.getRepaidInterest());
        updateAndStoreLoanRequest(loanLiquidationModel.getLoanRequestId(), LoanStatus.APPROVED,
                LoanActivityState.APPROVED, userProfileDto);

        loan.setLoanRequestType(LoanRequestType.PARTIAL_LIQUIDATION);
        loanRepository.save(loan);

        return PartialLiquidationResult.builder()
                .repaidAmounts(repaidAmountsDto)
                .remainingOutstandingBalance(
                        remainingOutstandingBal.compareTo(BigDecimal.ZERO) < 0
                                ? BigDecimal.ZERO
                                : remainingOutstandingBal
                )
                .repaymentSchedule(notificationSchedule)
                .responseMessage("Partial Loan Prepayment request approved.")
                .build();
    }

    private PartialLiquidationResult handlePrincipalOutstandingOnlyPartialLiquidationApproved(LoanLiquidationModel loanLiquidationModel,
                                                                                              LoanModel loan,
                                                                                              UserProfileDto userProfileDto,
                                                                                              AuditMetaInfoDto auditMetaInfoDto,
                                                                                              LoanOutstandingBalanceDto loanOutstandingBalanceDto,
                                                                                              LocalDate businessDate) {
        log.info("LoanLiquidationService | ReviewPartialLoanLiquidation : Approving PRINCIPAL_OUTSTANDING_ONLY partial liquidation");

        BigDecimal remainingOutstandingBal = loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()
                .subtract(loanLiquidationModel.getPrepaymentAmount());
        List<LoanRepaymentScheduleModel> repaymentSchedule = loanOutstandingBalanceDto.getLoanRepaymentSchedule();
        List<LoanRepaymentScheduleDto> notificationSchedule = List.of();

        // Principal-only: journals settle principal penalty portion + principal only (see processPayment).
        RepaidAmountsDto repaidAmountsDto = processPayment(loanOutstandingBalanceDto, loan, true,
                loanLiquidationModel, auditMetaInfoDto, "Partial loan liquidation");

        updatePDORepaymentScheduleWithPrincipalOnlyAmounts(
                repaymentSchedule, repaidAmountsDto, userProfileDto, businessDate);

        BigDecimal remainingPrincipalAfterLiquidation = loanOutstandingBalanceDto.getTotalPrincipalOwed()
                .subtract(repaidAmountsDto.getRepaidPrincipal() != null ? repaidAmountsDto.getRepaidPrincipal() : BigDecimal.ZERO);
        if (remainingPrincipalAfterLiquidation.compareTo(BigDecimal.ZERO) < 0) {
            remainingPrincipalAfterLiquidation = BigDecimal.ZERO;
        }

        BigDecimal preservedOutstandingPrincipal = calculatePreservedOutstandingPrincipal(repaymentSchedule, businessDate);
        BigDecimal futurePrincipalForRecalculation = remainingPrincipalAfterLiquidation
                .subtract(preservedOutstandingPrincipal)
                .max(BigDecimal.ZERO);

        if (remainingOutstandingBal.compareTo(BigDecimal.ZERO) == 0) {
            persistLoanRepaymentSchedule(loanOutstandingBalanceDto);
            notificationSchedule = buildNotificationScheduleFromModels(repaymentSchedule);
        } else {
            List<LoanRepaymentScheduleModel> futureSchedulesForRecalculation =
                    getFutureSchedulesForRecalculation(repaymentSchedule, businessDate);
            int futureScheduleCount = futureSchedulesForRecalculation.size();

            if (futureScheduleCount > 0) {
                LoanModel loanCopy = new LoanModel();
                modelMapper.map(loan, loanCopy);
                log.info("Principal-only partial liquidation | remaining principal {} | preserved {} | future principal {}",
                        remainingPrincipalAfterLiquidation, preservedOutstandingPrincipal, futurePrincipalForRecalculation);

                loanCopy.setPrincipal(roundBigDecimalAmount(futurePrincipalForRecalculation));
                loanCopy.setTenorValue(futureScheduleCount);
                loanCopy.setEquityContributionRequired(false);
                loanCopy.setEquityContribution(null);
                loanCopy.setLoanRequestType(LoanRequestType.PARTIAL_LIQUIDATION);

                log.info("LoanLiquidationService | ReviewPartialLoanLiquidation: recalculating future schedules in place for PRINCIPAL_OUTSTANDING_ONLY");
                List<LoanRepaymentScheduleDto> recalculatedSchedule = loanRepaymentScheduleService
                        .generatePartialLiquidationScheduleInPlace(loanCopy, futureSchedulesForRecalculation);
                updateFutureRepaymentScheduleInPlace(
                        repaymentSchedule,
                        recalculatedSchedule,
                        userProfileDto,
                        true,
                        businessDate
                );
                notificationSchedule = buildNotificationScheduleFromModels(repaymentSchedule);
            }
        }

        loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
        loanLiquidationModel.setTotalPaidPrincipal(repaidAmountsDto.getRepaidPrincipal());
        loanLiquidationModel.setTotalPaidPenalty(repaidAmountsDto.getRepaidPenalty());
        loanLiquidationModel.setTotalPaidInterest(repaidAmountsDto.getRepaidInterest());
        updateAndStoreLoanRequest(loanLiquidationModel.getLoanRequestId(), LoanStatus.APPROVED,
                LoanActivityState.APPROVED, userProfileDto);

        loan.setLoanRequestType(LoanRequestType.PARTIAL_LIQUIDATION);
        loanRepository.save(loan);

        return PartialLiquidationResult.builder()
                .repaidAmounts(repaidAmountsDto)
                .remainingOutstandingBalance(
                        remainingOutstandingBal.compareTo(BigDecimal.ZERO) < 0
                                ? BigDecimal.ZERO
                                : remainingOutstandingBal
                )
                .repaymentSchedule(notificationSchedule)
                .responseMessage("Partial Loan Prepayment request approved.")
                .build();
    }

    private PartialLiquidationResult handleInterestOutstandingOnlyPartialLiquidationApproved(LoanLiquidationModel loanLiquidationModel,
                                                                                             LoanModel loan,
                                                                                             UserProfileDto userProfileDto,
                                                                                             AuditMetaInfoDto auditMetaInfoDto,
                                                                                             LoanOutstandingBalanceDto loanOutstandingBalanceDto,
                                                                                             LocalDate businessDate) {
        log.info("LoanLiquidationService | ReviewPartialLoanLiquidation : Approving INTEREST_OUTSTANDING_ONLY partial liquidation");

        List<LoanRepaymentScheduleModel> schedulesToUpdate =
                loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loan.getLoanId()).stream()
                        .filter(schedule -> !schedule.isDeleted())
                        .filter(schedule -> resolveOutstandingInterestForInterestOnlyUpdate(schedule, businessDate)
                                .compareTo(BigDecimal.ZERO) > 0
                                || calculateInterestPortionOfOutstandingPenalty(schedule).compareTo(BigDecimal.ZERO) > 0)
                        .toList();
        if (schedulesToUpdate.isEmpty()) {
            throw new LoanLiquidationException(
                    "There are no accrued interest on this loan.", HttpStatus.BAD_REQUEST);
        }

        BigDecimal remainingOutstandingBal = loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()
                .subtract(loanLiquidationModel.getPrepaymentAmount());
        List<LoanRepaymentScheduleDto> notificationSchedule = List.of();

        // Interest-only: journals settle interest penalty portion + accrued interest only (see processPayment).
        RepaidAmountsDto repaidAmountsDto = processPayment(loanOutstandingBalanceDto, loan, true,
                loanLiquidationModel, auditMetaInfoDto, "Partial loan liquidation");

        updateRepaymentScheduleWithPaidAmountsForInterest(
                schedulesToUpdate, repaidAmountsDto, userProfileDto);

        log.info("LoanLiquidationService | ReviewPartialLoanLiquidation: updated accrued interest balances for INTEREST_OUTSTANDING_ONLY");

        if (remainingOutstandingBal.compareTo(BigDecimal.ZERO) == 0) {
            persistLoanRepaymentSchedule(loanOutstandingBalanceDto);
        }
        notificationSchedule = buildNotificationScheduleFromModels(
                loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loan.getLoanId()));

        loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
        loanLiquidationModel.setTotalPaidPrincipal(repaidAmountsDto.getRepaidPrincipal());
        loanLiquidationModel.setTotalPaidPenalty(repaidAmountsDto.getRepaidPenalty());
        loanLiquidationModel.setTotalPaidInterest(repaidAmountsDto.getRepaidInterest());
        updateAndStoreLoanRequest(loanLiquidationModel.getLoanRequestId(), LoanStatus.APPROVED,
                LoanActivityState.APPROVED, userProfileDto);

        loan.setLoanRequestType(LoanRequestType.PARTIAL_LIQUIDATION);
        loanRepository.save(loan);

        return PartialLiquidationResult.builder()
                .repaidAmounts(repaidAmountsDto)
                .remainingOutstandingBalance(
                        remainingOutstandingBal.compareTo(BigDecimal.ZERO) < 0
                                ? BigDecimal.ZERO
                                : remainingOutstandingBal
                )
                .repaymentSchedule(notificationSchedule)
                .responseMessage("Partial Loan Prepayment request approved.")
                .build();
    }

    private List<LoanRepaymentScheduleDto> buildNotificationScheduleFromModels(List<LoanRepaymentScheduleModel> schedules) {
        if (schedules == null) {
            return List.of();
        }

        return schedules.stream()
                .filter(schedule -> !schedule.isDeleted())
                .filter(schedule -> schedule.getPaymentStatus() == null || schedule.getPaymentStatus() != LoanRepaymentStatus.PAID)
                .sorted(java.util.Comparator.comparing(LoanRepaymentScheduleModel::getDueDate))
                .map(this::toLoanRepaymentScheduleDto)
                .toList();
    }

    private LoanRepaymentScheduleDto toLoanRepaymentScheduleDto(LoanRepaymentScheduleModel model) {
        LoanRepaymentScheduleDto dto = new LoanRepaymentScheduleDto();
        dto.setId(model.getId());
        dto.setLoanId(model.getLoanId());
        dto.setDueDate(model.getDueDate());
        dto.setPrincipal(model.getPrincipal());
        dto.setInterest(model.getInterest());
        dto.setTotalAmount(model.getTotalAmount());
        dto.setOutstandingPrincialBalance(model.getOutstandingPrincipalBalance());
        dto.setOpeningPrincialBalance(model.getOpeningPrincipalBalance());
        dto.setCurrency(model.getCurrency());
        dto.setPaymentStatus(model.getPaymentStatus());
        dto.setLoanStatus(model.getLoanStatus());
        dto.setScheduleStartDate(model.getScheduleStartDate());
        dto.setGracePeriod(model.getGracePeriod());
        dto.setPeriodsInDay(model.getPeriodsInDay());
        dto.setDeferredInterest(model.getDeferredInterest());
        dto.setAccuredInterest(model.getInterestAccrued());
        dto.setTotalOutstandingBalance(model.getTotalOutstandingBalance());
        return dto;
    }



    private PartialLiquidationResult handlePartLiquidationApprovedRequest(LoanLiquidationModel loanLiquidationModel, LoanModel loan,
                                         UserProfileDto userProfileDto, AuditMetaInfoDto auditMetaInfoDto) {


        log.info("LoanLiquidationService | ReviewPartialLoanLiquidation : Approving partial loan liquidation");
        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan,
                true);
        LocalDate businessDate = CommonUtil.businessDate(camsService);
        RepaidAmountsDto repaidAmountsDto;
        List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = new ArrayList<>();

        boolean isInterestOutstandingOnly = PartialLiquidationAllocationType.INTEREST_OUTSTANDING_ONLY
                .equals(loanLiquidationModel.getAllocationType());
        boolean isPrincipalOutstandingOnly = PartialLiquidationAllocationType.PRINCIPAL_OUTSTANDING_ONLY
                .equals(loanLiquidationModel.getAllocationType());
        boolean isDefaultOrdered = PartialLiquidationAllocationType.DEFAULT_ORDERED
                .equals(loanLiquidationModel.getAllocationType());
        boolean isDefaultOrderedWithinPastDueObligation = isDefaultOrdered
                && loanLiquidationModel.getPrepaymentAmount()
                .compareTo(loanOutstandingBalanceDto.getPastDueObligationAmount()) <= 0;

        if (isInterestOutstandingOnly) {
            loanRepaymentScheduleModels =
                    loanRepaymentScheduleRepository
                            .findAllDueAndUnpaidScheduleWithInterestAccruedByLoanId(loan.getLoanId());
            if (loanRepaymentScheduleModels.isEmpty()) {
                throw new LoanLiquidationException(
                        "There are no accrued interest on this loan.", HttpStatus.BAD_REQUEST);
            }
        }

        BigDecimal remainingOutstandingBal = loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()
                .subtract(loanLiquidationModel.getPrepaymentAmount());
        List<LoanRepaymentScheduleModel> repaymentSchedule = loanOutstandingBalanceDto.getLoanRepaymentSchedule();

        if (isDefaultOrderedWithinPastDueObligation) {
            // DEFAULT_ORDERED with prepayment within PDO: settle past-due rows only, no schedule regeneration.
            repaidAmountsDto = processPayment(loanOutstandingBalanceDto, loan, true,
                    loanLiquidationModel, auditMetaInfoDto, "Partial loan liquidation");
            updatePDORepaymentScheduleWithPaidAmounts(repaymentSchedule, repaidAmountsDto, businessDate);

            if (remainingOutstandingBal.compareTo(BigDecimal.ZERO) == 0) {
                persistLoanRepaymentSchedule(loanOutstandingBalanceDto);
//                closeOffLoan(loan, LoanRequestType.PARTIAL_LIQUIDATION);
            }

        } else {
            repaidAmountsDto = processPayment(loanOutstandingBalanceDto, loan, true,
                    loanLiquidationModel, auditMetaInfoDto, "Partial loan liquidation");

            if (isPrincipalOutstandingOnly) {
                updatePDORepaymentScheduleWithPrincipalOnlyAmounts(
                        repaymentSchedule, repaidAmountsDto, userProfileDto, businessDate);
            } else if (isInterestOutstandingOnly) {
                updateRepaymentScheduleWithPaidAmountsForInterest(
                        loanRepaymentScheduleModels, repaidAmountsDto, userProfileDto);
            } else {
                // DEFAULT_ORDERED with prepayment above PDO
                updatePDORepaymentScheduleWithPaidAmounts(repaymentSchedule, repaidAmountsDto, businessDate);
            }

            BigDecimal remainingPrincipalAfterLiquidation = loanOutstandingBalanceDto.getTotalPrincipalOwed()
                    .subtract(repaidAmountsDto.getRepaidPrincipal() != null ? repaidAmountsDto.getRepaidPrincipal() : BigDecimal.ZERO);
            if (remainingPrincipalAfterLiquidation.compareTo(BigDecimal.ZERO) < 0) {
                remainingPrincipalAfterLiquidation = BigDecimal.ZERO;
            }

            BigDecimal preservedOutstandingPrincipal = calculatePreservedOutstandingPrincipal(
                    loanOutstandingBalanceDto.getLoanRepaymentSchedule(), businessDate);
            BigDecimal futurePrincipalForRecalculation = remainingPrincipalAfterLiquidation
                    .subtract(preservedOutstandingPrincipal)
                    .max(BigDecimal.ZERO);

            // Get a copy of LoanModel for generating repayment schedule
            LoanModel loanCopy = new LoanModel();
            modelMapper.map(loan, loanCopy);
            log.info("New principal {}", remainingPrincipalAfterLiquidation);
            log.info("Preserved outstanding principal {}", preservedOutstandingPrincipal);
            log.info("Future principal for recalculation {}", futurePrincipalForRecalculation);

            loanCopy.setPrincipal(roundBigDecimalAmount(futurePrincipalForRecalculation));
            List<LoanRepaymentScheduleModel> futureSchedulesForRecalculation =
                    getFutureSchedulesForRecalculation(loanOutstandingBalanceDto.getLoanRepaymentSchedule(), businessDate);
            int futureScheduleCount = futureSchedulesForRecalculation.size();
            loanCopy.setTenorValue(futureScheduleCount);
            loanCopy.setEquityContributionRequired(false);
            loanCopy.setEquityContribution(null);
            // Preserve the existing schedule timeline: anchor on the NEXT scheduled due date (not "last due date"),
            // so partial liquidation recomputes amounts without shifting/removing installments.
//            if (loanOutstandingBalanceDto.getNextRepaymentDate() != null) {
//                loanCopy.setRepaymentStartDate(loanOutstandingBalanceDto.getNextRepaymentDate());
//            } else {
//            loanCopy.setRepaymentStartDate(loanOutstandingBalanceDto.getLastDueDate());
//            }
            loanCopy.setLoanRequestType(LoanRequestType.PARTIAL_LIQUIDATION);

            //In case the partial liquidation fully liquidates the loan
            if (remainingOutstandingBal.compareTo(BigDecimal.ZERO) == 0) {
                persistLoanRepaymentSchedule(loanOutstandingBalanceDto);
                closeOffLoan(loan, LoanRequestType.PARTIAL_LIQUIDATION);

            } else if (futureScheduleCount > 0) {
                if (isDefaultOrdered) {
                    log.info("LoanLiquidationService | ReviewPartialLoanLiquidation: recalculating future schedules in place for DEFAULT_ORDERED");
                    List<LoanRepaymentScheduleDto> recalculatedSchedule = loanRepaymentScheduleService
                            .generatePartialLiquidationScheduleInPlace(loanCopy, futureSchedulesForRecalculation);
                    updateFutureRepaymentScheduleInPlace(
                            repaymentSchedule,
                            recalculatedSchedule,
                            userProfileDto,
                            false,
                            businessDate
                        );
                } else if (isPrincipalOutstandingOnly) {
                    log.info("LoanLiquidationService | ReviewPartialLoanLiquidation: recalculating future schedules in place for PRINCIPAL_OUTSTANDING_ONLY");
                    List<LoanRepaymentScheduleDto> recalculatedSchedule = loanRepaymentScheduleService
                            .generatePartialLiquidationScheduleInPlace(loanCopy, futureSchedulesForRecalculation);
                    updateFutureRepaymentScheduleInPlace(
                            repaymentSchedule,
                            recalculatedSchedule,
                            userProfileDto,
                            true,
                            businessDate
                        );
                } else if (isInterestOutstandingOnly) {
                    log.info("LoanLiquidationService | ReviewPartialLoanLiquidation: updated accrued interest balances for INTEREST_OUTSTANDING_ONLY");
                } else {
                    log.info("LoanLiquidationService | ReviewPartialLoanLiquidation: generating repayment schedule for allocation type {}",
                            loanLiquidationModel.getAllocationType());
                    // IMPORTANT: this is not a "loan modification" schedule; we want to preserve existing due dates.
                    // For principal-only liquidation, regenerate on the reduced principal only and leave accrued
                    // interest where it is instead of moving it into the new schedule.
                    loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanCopy, false, false, true,
                            false,
                            BigDecimal.ZERO
                    );
                }
            }

        }

        loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
        loanLiquidationModel.setTotalPaidPrincipal(repaidAmountsDto.getRepaidPrincipal());
        loanLiquidationModel.setTotalPaidPenalty(repaidAmountsDto.getRepaidPenalty());
        loanLiquidationModel.setTotalPaidInterest(repaidAmountsDto.getRepaidInterest());
        updateAndStoreLoanRequest(loanLiquidationModel.getLoanRequestId(), LoanStatus.APPROVED,
                LoanActivityState.APPROVED, userProfileDto);

        loan.setLoanRequestType(LoanRequestType.PARTIAL_LIQUIDATION);
        loanRepository.save(loan);

        return PartialLiquidationResult.builder()
                .repaidAmounts(repaidAmountsDto)
                .remainingOutstandingBalance(
                        remainingOutstandingBal.compareTo(BigDecimal.ZERO) < 0
                                ? BigDecimal.ZERO
                                : remainingOutstandingBal
                )
                .responseMessage("Partial Loan Prepayment request approved.")
                .build();
    }


    private String handlePartLiquidationRejectedRequest(LoanLiquidationModel loanLiquidationModel, UserProfileDto userProfileDto) {

        log.info("LoanLiquidationService | ReviewPartialLoanLiquidation : rejecting Partial loan liquidation");
        loanLiquidationModel.setStatus(LiquidationStatus.DECLINED);
        loanLiquidationRepository.save(loanLiquidationModel);
        updateAndStoreLoanRequest(loanLiquidationModel.getLoanRequestId(), LoanStatus.CLOSED_REJECTED,
                LoanActivityState.IN_ISSUE, userProfileDto);

        return "Partial Loan Prepayment request rejected.";
    }


    private void closeOffLoan(LoanModel loan, LoanRequestType loanRequestType) {
        log.info("Closing off loan because loan outstanding balance has been cleared");
        loan.setStatus(LoanStatus.CLOSED_PAID_OFF);
        loan.setApplicationStage(LoanActivityState.CLOSED);
        loan.setLoanRequestType(loanRequestType);
        loanRepository.save(loan);
    }



    private void updatePDORepaymentScheduleWithPaidAmounts(
            List<LoanRepaymentScheduleModel> repaymentScheduleModels,
            RepaidAmountsDto repaidAmountsDto,
            LocalDate businessDate) {
        BigDecimal remainingPenalty = repaidAmountsDto.getRepaidPenalty() != null ? repaidAmountsDto.getRepaidPenalty() : BigDecimal.ZERO;
        BigDecimal remainingInterest = repaidAmountsDto.getRepaidInterest() != null ? repaidAmountsDto.getRepaidInterest() : BigDecimal.ZERO;
        BigDecimal remainingPrincipal = repaidAmountsDto.getRepaidPrincipal() != null ? repaidAmountsDto.getRepaidPrincipal() : BigDecimal.ZERO;


        for (LoanRepaymentScheduleModel schedule : repaymentScheduleModels) {

            boolean atLeastAPaymentWasMadeForThisSchedule = remainingPrincipal.compareTo(BigDecimal.ZERO) > 0 || remainingInterest.compareTo(BigDecimal.ZERO) > 0;

            BigDecimal penalty = schedule.getPenalty() == null ? BigDecimal.ZERO : schedule.getPenalty();
            BigDecimal interest = schedule.getInterest() == null ? BigDecimal.ZERO : schedule.getInterest();
            BigDecimal principal = schedule.getPrincipal() == null ? BigDecimal.ZERO : schedule.getPrincipal();

            BigDecimal penaltyPaid = schedule.getPenaltyPaid() == null ? BigDecimal.ZERO : schedule.getPenaltyPaid();
            BigDecimal interestPaid = schedule.getInterestPaid() == null ? BigDecimal.ZERO : schedule.getInterestPaid();
            BigDecimal principalPaid = schedule.getPrincipalPaid() == null ? BigDecimal.ZERO : schedule.getPrincipalPaid();

            if (isEligibleForUpdate(schedule, businessDate)) {
                remainingPenalty = updateComponent(schedule, remainingPenalty, penalty, penaltyPaid, schedule::setPenaltyPaid, false);
                remainingInterest = updateComponent(schedule, remainingInterest, interest, interestPaid, schedule::setInterestPaid, true);
                remainingPrincipal = updateComponent(schedule, remainingPrincipal, principal, principalPaid, schedule::setPrincipalPaid, true);
                updatePaymentStatus(schedule, atLeastAPaymentWasMadeForThisSchedule);
            }
        }
        loanRepaymentScheduleRepository.saveAll(repaymentScheduleModels);
    }

    private void updatePDORepaymentScheduleWithPrincipalOnlyAmounts(
            List<LoanRepaymentScheduleModel> repaymentScheduleModels,
            RepaidAmountsDto repaidAmountsDto,
            UserProfileDto userProfileDto,
            LocalDate businessDate
    ) {
        BigDecimal remainingPrincipal = repaidAmountsDto == null ? BigDecimal.ZERO : defaultIfNull(repaidAmountsDto.getRepaidPrincipal());
        BigDecimal remainingPenaltyPrincipalPortion = repaidAmountsDto == null ? BigDecimal.ZERO : defaultIfNull(repaidAmountsDto.getRepaidPenalty());
        if (remainingPrincipal.compareTo(BigDecimal.ZERO) <= 0
                && remainingPenaltyPrincipalPortion.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LocalDateTime now = LocalDateTime.now();

        for (LoanRepaymentScheduleModel schedule : repaymentScheduleModels) {
            if (remainingPrincipal.compareTo(BigDecimal.ZERO) <= 0
                    && remainingPenaltyPrincipalPortion.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            if (!isEligibleForUpdate(schedule, businessDate)) {
                continue;
            }

            boolean atLeastAPaymentWasMadeForThisSchedule = false;
            BigDecimal totalAmountPaid = defaultIfNull(schedule.getTotalAmountPaid());

            BigDecimal principal = defaultIfNull(schedule.getPrincipal());
            BigDecimal principalPaid = defaultIfNull(schedule.getPrincipalPaid());
            BigDecimal outstandingPrincipal = principal.subtract(principalPaid).max(BigDecimal.ZERO);
            BigDecimal principalToApply = remainingPrincipal.min(outstandingPrincipal);
            if (principalToApply.compareTo(BigDecimal.ZERO) > 0) {
                principalPaid = principalPaid.add(principalToApply);
                totalAmountPaid = totalAmountPaid.add(principalToApply);
                remainingPrincipal = remainingPrincipal.subtract(principalToApply);
                schedule.setPrincipalPaid(principalPaid);
                atLeastAPaymentWasMadeForThisSchedule = true;
            }

            // Principal-only liquidation may only settle the remaining principal share of the split penalty bucket.
            BigDecimal principalPenaltyPortion = calculatePrincipalPortionOfOutstandingPenalty(schedule);
            BigDecimal penaltyPrincipalToApply = remainingPenaltyPrincipalPortion.min(principalPenaltyPortion);
            if (penaltyPrincipalToApply.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal penaltyPaid = defaultIfNull(schedule.getPenaltyPaid()).add(penaltyPrincipalToApply);
                totalAmountPaid = totalAmountPaid.add(penaltyPrincipalToApply);
                remainingPenaltyPrincipalPortion = remainingPenaltyPrincipalPortion.subtract(penaltyPrincipalToApply);
                schedule.setPenaltyPaid(penaltyPaid);
                atLeastAPaymentWasMadeForThisSchedule = true;
            }

            if (!atLeastAPaymentWasMadeForThisSchedule) {
                continue;
            }

            schedule.setTotalAmountPaid(totalAmountPaid);
            schedule.setLastModifiedBy(reviewerFullName);
            schedule.setLastModifiedById(userProfileDto.getId());
            schedule.setLastModifiedDate(now);
            updateDerivedOutstandingBalances(schedule);
            updatePaymentStatus(schedule, true);
        }

        loanRepaymentScheduleRepository.saveAll(repaymentScheduleModels);
    }

    private BigDecimal calculatePrincipalPortionOfOutstandingPenalty(LoanRepaymentScheduleModel schedule) {
        return resolvePenaltySplitState(schedule).remainingPrincipalPortion();
    }

    private BigDecimal calculateInterestPortionOfOutstandingPenalty(LoanRepaymentScheduleModel schedule) {
        return resolvePenaltySplitState(schedule).remainingInterestPortion();
    }

    private BigDecimal calculatePrincipalPortionOfOutstandingPenalty(
            List<LoanRepaymentScheduleModel> schedules, LocalDate businessDate) {
        return schedules.stream()
                .filter(schedule -> isEligibleForUpdate(schedule, businessDate))
                .map(this::calculatePrincipalPortionOfOutstandingPenalty)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal calculateInterestPortionOfOutstandingPenalty(
            List<LoanRepaymentScheduleModel> schedules, LocalDate businessDate) {
        return schedules.stream()
                .filter(schedule -> isEligibleForUpdate(schedule, businessDate))
                .map(this::calculateInterestPortionOfOutstandingPenalty)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private PenaltySplitState resolvePenaltySplitState(LoanRepaymentScheduleModel schedule) {
        BigDecimal penalty = defaultIfNull(schedule.getPenalty());
        BigDecimal penaltyOnPrincipal = defaultIfNull(schedule.getPenaltyOnPrincipal());
        BigDecimal penaltyOnInterest = defaultIfNull(schedule.getPenaltyOnInterest());
        BigDecimal penaltyPaid = defaultIfNull(schedule.getPenaltyPaid());

        // Split fields not populated (legacy loans): derive from outstanding P/I ratio
        // so that both PRINCIPAL_OUTSTANDING_ONLY and INTEREST_OUTSTANDING_ONLY
        // allocations settle the correct share of penalty.
        if (penaltyOnPrincipal.compareTo(BigDecimal.ZERO) == 0
                && penaltyOnInterest.compareTo(BigDecimal.ZERO) == 0
                && penalty.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal outstandingInterest = defaultIfNull(schedule.getInterest())
                    .subtract(defaultIfNull(schedule.getInterestPaid())).max(BigDecimal.ZERO);
            BigDecimal outstandingPrincipal = defaultIfNull(schedule.getPrincipal())
                    .subtract(defaultIfNull(schedule.getPrincipalPaid())).max(BigDecimal.ZERO);
            BigDecimal outstandingTotal = outstandingInterest.add(outstandingPrincipal);
            if (outstandingTotal.compareTo(BigDecimal.ZERO) > 0) {
                penaltyOnInterest = penalty.multiply(
                        outstandingInterest.divide(outstandingTotal, 10, RoundingMode.HALF_UP));
                penaltyOnPrincipal = penalty.subtract(penaltyOnInterest);
            } else {
                penaltyOnInterest = penalty;
            }
        }

        BigDecimal safePenaltyPaid = penaltyPaid.min(penalty).max(BigDecimal.ZERO);
        BigDecimal principalPaidPortion = safePenaltyPaid.min(penaltyOnPrincipal);
        BigDecimal interestPaidPortion = safePenaltyPaid.subtract(principalPaidPortion)
                .min(penaltyOnInterest)
                .max(BigDecimal.ZERO);

        BigDecimal remainingPrincipalPortion = penaltyOnPrincipal.subtract(principalPaidPortion).max(BigDecimal.ZERO);
        BigDecimal remainingInterestPortion = penaltyOnInterest.subtract(interestPaidPortion).max(BigDecimal.ZERO);

        return new PenaltySplitState(remainingPrincipalPortion, remainingInterestPortion);
    }


    private PenaltySplitState resolvePenaltySplitState1(LoanRepaymentScheduleModel schedule) {
        BigDecimal penalty = defaultIfNull(schedule.getPenalty());
        BigDecimal penaltyOnPrincipal = defaultIfNull(schedule.getPenaltyOnPrincipal());
        BigDecimal penaltyOnInterest = defaultIfNull(schedule.getPenaltyOnInterest());
        BigDecimal penaltyPaid = defaultIfNull(schedule.getPenaltyPaid());


        BigDecimal safePenaltyPaid = penaltyPaid.min(penalty).max(BigDecimal.ZERO);
        BigDecimal principalPaidPortion = safePenaltyPaid.min(penaltyOnPrincipal);
        BigDecimal interestPaidPortion = safePenaltyPaid.subtract(principalPaidPortion).max(BigDecimal.ZERO);

        BigDecimal remainingPrincipalPortion = penaltyOnPrincipal.subtract(principalPaidPortion).max(BigDecimal.ZERO);
        BigDecimal remainingInterestPortion = penaltyOnInterest.subtract(interestPaidPortion).max(BigDecimal.ZERO);

        return new PenaltySplitState(remainingPrincipalPortion, remainingInterestPortion);
    }

    private record PenaltySplitState(BigDecimal remainingPrincipalPortion, BigDecimal remainingInterestPortion) {}

    /**
     * Populates lm_penalty_on_interest and lm_penalty_on_principal for legacy schedules
     * where these columns were never written by the accrual service. Safe to call on
     * every liquidation — skipped when the split is already populated.
     */
    private void backfillPenaltySplit(LoanRepaymentScheduleModel schedule) {
        BigDecimal penalty = defaultIfNull(schedule.getPenalty());
        if (penalty.compareTo(BigDecimal.ZERO) == 0) {
            return;
        }
        if (defaultIfNull(schedule.getPenaltyOnPrincipal()).compareTo(BigDecimal.ZERO) != 0
                || defaultIfNull(schedule.getPenaltyOnInterest()).compareTo(BigDecimal.ZERO) != 0) {
            return;
        }
        BigDecimal outstandingInterest = defaultIfNull(schedule.getInterest())
                .subtract(defaultIfNull(schedule.getInterestPaid())).max(BigDecimal.ZERO);
        BigDecimal outstandingPrincipal = defaultIfNull(schedule.getPrincipal())
                .subtract(defaultIfNull(schedule.getPrincipalPaid())).max(BigDecimal.ZERO);
        BigDecimal outstandingTotal = outstandingInterest.add(outstandingPrincipal);
        if (outstandingTotal.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal interestShare = outstandingInterest.divide(outstandingTotal, 10, RoundingMode.HALF_UP);
            BigDecimal penaltyOnInterest = penalty.multiply(interestShare).setScale(2, RoundingMode.HALF_UP);
            schedule.setPenaltyOnInterest(penaltyOnInterest);
            schedule.setPenaltyOnPrincipal(penalty.subtract(penaltyOnInterest));
        } else {
            schedule.setPenaltyOnInterest(penalty);
            schedule.setPenaltyOnPrincipal(BigDecimal.ZERO);
        }
    }

    /**
     * Replaces future installment rows after partial liquidation: marks the previous rows as deleted (retained
     * for history) and persists new rows with recalculated principal/interest amounts.
     */
    private void updateFutureRepaymentScheduleInPlace(
            List<LoanRepaymentScheduleModel> existingSchedules,
            List<LoanRepaymentScheduleDto> recalculatedSchedule,
            UserProfileDto userProfileDto,
            boolean preserveAccruedInterest,
            LocalDate businessDate
    ) {
        List<LoanRepaymentScheduleModel> futureSchedules =
                getFutureSchedulesForRecalculation(existingSchedules, businessDate);

        if (futureSchedules.isEmpty() || recalculatedSchedule.isEmpty()) {
            return;
        }

        if (futureSchedules.size() != recalculatedSchedule.size()) {
            throw new LoanLiquidationException(
                    String.format(
                            "Unable to update repayment schedule in place. Existing future schedule count=%s, recalculated count=%s",
                            futureSchedules.size(),
                            recalculatedSchedule.size()
                    ),
                    HttpStatus.BAD_REQUEST
            );
        }

        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LocalDateTime now = LocalDateTime.now();

        List<LoanRepaymentScheduleModel> replacements = new ArrayList<>(futureSchedules.size());

        for (int i = 0; i < futureSchedules.size(); i++) {
            LoanRepaymentScheduleModel existing = futureSchedules.get(i);
            LoanRepaymentScheduleDto recalculated = recalculatedSchedule.get(i);

            existing.setDeleted(true);
            existing.setDeletedDate(now);
            existing.setDeletedById(userProfileDto.getId());
            existing.setDeleteBy(reviewerFullName);
            existing.setLastModifiedBy(reviewerFullName);
            existing.setLastModifiedById(userProfileDto.getId());
            existing.setLastModifiedDate(now);

            replacements.add(copyFutureScheduleForPartialLiquidationReplacement(
                    existing,
                    recalculated,
                    preserveAccruedInterest,
                    reviewerFullName,
                    userProfileDto.getId(),
                    now
            ));
        }

        loanRepaymentScheduleRepository.saveAll(futureSchedules);
        loanRepaymentScheduleRepository.saveAll(replacements);
    }

    private LoanRepaymentScheduleModel copyFutureScheduleForPartialLiquidationReplacement(
            LoanRepaymentScheduleModel existing,
            LoanRepaymentScheduleDto recalculated,
            boolean preserveAccruedInterest,
            String reviewerFullName,
            UUID reviewerId,
            LocalDateTime now
    ) {
        LoanRepaymentScheduleModel n = new LoanRepaymentScheduleModel();
        n.setLoanId(existing.getLoanId());
        n.setTenantId(existing.getTenantId());
        n.setLienId(existing.getLienId());
        n.setCurrency(existing.getCurrency());

        n.setDueDate(existing.getDueDate());
        n.setScheduleStartDate(existing.getScheduleStartDate());
        n.setGracePeriod(existing.getGracePeriod());
        n.setPeriodsInDay(existing.getPeriodsInDay());
        n.setDateFullyPaid(existing.getDateFullyPaid());
        n.setPaymentStatus(existing.getPaymentStatus());
        n.setLoanStatus(existing.getLoanStatus());

        n.setFees(existing.getFees());
        n.setFeesAccrued(existing.getFeesAccrued());
        n.setFeesPaid(existing.getFeesPaid());
        n.setTaxes(existing.getTaxes());
        n.setTaxesPaid(existing.getTaxesPaid());
        n.setPenalty(existing.getPenalty());
        n.setPenaltyOnInterest(existing.getPenaltyOnInterest());
        n.setPenaltyOnPrincipal(existing.getPenaltyOnPrincipal());
        n.setPenaltyPaid(existing.getPenaltyPaid());
        n.setPrincipalPaid(existing.getPrincipalPaid());
        n.setInterestPaid(existing.getInterestPaid());
        n.setTotalAmountPaid(existing.getTotalAmountPaid());
        n.setOutstandingInterestBalance(existing.getOutstandingInterestBalance());
        n.setOutstandingPenaltyBalance(existing.getOutstandingPenaltyBalance());

        n.setPrincipal(recalculated.getPrincipal());
        n.setInterest(recalculated.getInterest());
        n.setTotalAmount(recalculated.getTotalAmount());
        n.setOpeningPrincipalBalance(recalculated.getOpeningPrincialBalance());
        n.setOutstandingPrincipalBalance(recalculated.getOutstandingPrincialBalance());
        if (!preserveAccruedInterest) {
            n.setInterestAccrued(recalculated.getAccuredInterest());
        } else {
            n.setInterestAccrued(existing.getInterestAccrued());
        }
        n.setDeferredInterest(recalculated.getDeferredInterest());
        n.setTotalOutstandingBalance(recalculated.getTotalOutstandingBalance());

        n.setCreatedBy(reviewerFullName);
        n.setCreatedById(reviewerId);
        n.setDateCreated(now);
        n.setLastModifiedBy(reviewerFullName);
        n.setLastModifiedById(reviewerId);
        n.setLastModifiedDate(now);
        n.setDeleted(false);
        return n;
    }

    private int countFutureSchedulesForRecalculation(List<LoanRepaymentScheduleModel> schedules, LocalDate businessDate) {
        return getFutureSchedulesForRecalculation(schedules, businessDate).size();
    }

    private List<LoanRepaymentScheduleModel> getFutureSchedulesForRecalculation(
            List<LoanRepaymentScheduleModel> schedules, LocalDate businessDate) {
        return schedules.stream()
                .filter(schedule -> isFutureScheduleForRecalculation(schedule, businessDate))
                .sorted(java.util.Comparator.comparing(LoanRepaymentScheduleModel::getDueDate))
                .toList();
    }

    private void updateDerivedOutstandingBalances(LoanRepaymentScheduleModel schedule) {
        BigDecimal outstandingPrincipal = defaultIfNull(schedule.getPrincipal())
                .subtract(defaultIfNull(schedule.getPrincipalPaid()))
                .max(BigDecimal.ZERO);
        BigDecimal outstandingInterest = defaultIfNull(schedule.getInterest())
                .subtract(defaultIfNull(schedule.getInterestPaid()))
                .max(BigDecimal.ZERO);
        BigDecimal outstandingPenalty = defaultIfNull(schedule.getPenalty())
                .subtract(defaultIfNull(schedule.getPenaltyPaid()))
                .max(BigDecimal.ZERO);

        BigDecimal roundedOutstandingInterest = roundBigDecimalAmount(outstandingInterest);
        BigDecimal roundedOutstandingPenalty = roundBigDecimalAmount(outstandingPenalty);

        schedule.setOutstandingPrincipalBalance(outstandingPrincipal);
        schedule.setOutstandingInterestBalance(roundedOutstandingInterest);
        schedule.setOutstandingPenaltyBalance(roundedOutstandingPenalty);
        schedule.setTotalOutstandingBalance(
                outstandingPrincipal.add(roundedOutstandingInterest).add(roundedOutstandingPenalty)
        );
    }

    private BigDecimal calculatePreservedOutstandingPrincipal(List<LoanRepaymentScheduleModel> schedules, LocalDate businessDate) {
        return schedules.stream()
                .filter(schedule -> !isFutureScheduleForRecalculation(schedule, businessDate))
                .map(schedule -> defaultIfNull(schedule.getPrincipal())
                        .subtract(defaultIfNull(schedule.getPrincipalPaid()))
                        .max(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean isEligibleForUpdate(LoanRepaymentScheduleModel schedule, LocalDate businessDate) {
        return isScheduleExpired(schedule, businessDate) ||
                LoanRepaymentStatus.LATE.equals(schedule.getPaymentStatus()) ||
                LoanRepaymentStatus.DUE.equals(schedule.getPaymentStatus()) ||
                (schedule.getLoanStatus() != null &&LoanRepaymentStatus.DUE.equals(schedule.getLoanStatus())) ||
                (schedule.getLoanStatus() != null &&LoanRepaymentStatus.PAST_DUE.equals(schedule.getLoanStatus())) ||
                (schedule.getLoanStatus() != null &&LoanRepaymentStatus.GRACE.equals(schedule.getLoanStatus())) ||
                LoanRepaymentStatus.PARTIALLY_PAID.equals(schedule.getPaymentStatus());
    }

    private boolean isFutureScheduleForRecalculation(LoanRepaymentScheduleModel schedule, LocalDate businessDate) {
        if (schedule.getDueDate() == null || !schedule.getDueDate().isAfter(businessDate)) {
            return false;
        }

        LoanRepaymentStatus paymentStatus = schedule.getPaymentStatus();
        LoanRepaymentStatus loanStatus = schedule.getLoanStatus();

        return !LoanRepaymentStatus.PAID.equals(paymentStatus)
                && !LoanRepaymentStatus.PARTIALLY_PAID.equals(paymentStatus)
                && (paymentStatus == null
                || LoanRepaymentStatus.NOT_DUE.equals(paymentStatus)
                || LoanRepaymentStatus.NOT_PAID.equals(paymentStatus)
                || loanStatus == null
                || LoanRepaymentStatus.NOT_DUE.equals(loanStatus)
                || LoanRepaymentStatus.NOT_PAID.equals(loanStatus));
    }

    private BigDecimal updateComponent(LoanRepaymentScheduleModel schedule, BigDecimal remainingAmount, BigDecimal total, BigDecimal paid, Consumer<BigDecimal> setPaid, boolean addToTotal) {
        BigDecimal outstanding = total.subtract((paid != null && paid.compareTo(BigDecimal.ZERO) > 0) ? paid : BigDecimal.ZERO);
        BigDecimal amountToApply = remainingAmount.min(outstanding);
        if (addToTotal) {
            setPaid.accept((paid != null ? paid : BigDecimal.ZERO).add(amountToApply));
            schedule.setTotalAmountPaid((schedule.getTotalAmountPaid() == null ? BigDecimal.ZERO : schedule.getTotalAmountPaid()).add(amountToApply));
        } else {
            schedule.setPenaltyPaid((schedule.getPenaltyPaid() == null ? BigDecimal.ZERO : schedule.getPenaltyPaid()).add(amountToApply));
        }
        return remainingAmount.subtract(amountToApply);
    }
    private void updatePaymentStatus(LoanRepaymentScheduleModel schedule, Boolean atLeastAPaymentWasMadeForThisSchedule) {

        BigDecimal penalty = schedule.getPenalty() == null ? BigDecimal.ZERO : schedule.getPenalty();

        boolean fullyPaid = schedule.getPrincipal().compareTo(schedule.getPrincipalPaid() != null ? schedule.getPrincipalPaid() : BigDecimal.ZERO) == 0 &&
                schedule.getInterest().compareTo(schedule.getInterestPaid() != null ? schedule.getInterestPaid() : BigDecimal.ZERO) == 0 &&
                penalty.compareTo(schedule.getPenaltyPaid() != null ? schedule.getPenaltyPaid() : BigDecimal.ZERO) == 0;

        if (fullyPaid) {
            schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
            schedule.setDateFullyPaid(LocalDate.now());
        } else if (atLeastAPaymentWasMadeForThisSchedule) {
            schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
        }
    }

    private boolean isScheduleExpired(LoanRepaymentScheduleModel schedule, LocalDate businessDate) {
        if (schedule.getDueDate() == null || businessDate == null) {
            return false;
        }
        return businessDate.isAfter(schedule.getDueDate());
    }

    /**
     * Mirrors {@link LoanOutstandingBalanceCalculator}: past-due buckets use contractual interest minus paid;
     * not-yet-due rows use {@code interestAccrued}.
     */
    private boolean usesContractualOutstandingInterest(LoanRepaymentScheduleModel schedule, LocalDate businessDate) {
        if (isScheduleExpired(schedule, businessDate)) {
            return true;
        }
        LoanRepaymentStatus paymentStatus = schedule.getPaymentStatus();
        if (paymentStatus != null && EnumSet.of(
                LoanRepaymentStatus.LATE,
                LoanRepaymentStatus.GRACE,
                LoanRepaymentStatus.PAST_DUE,
                LoanRepaymentStatus.DUE,
                LoanRepaymentStatus.PARTIALLY_PAID
        ).contains(paymentStatus)) {
            return true;
        }
        LoanRepaymentStatus loanStatus = schedule.getLoanStatus();
        return loanStatus != null && EnumSet.of(
                LoanRepaymentStatus.LATE,
                LoanRepaymentStatus.GRACE,
                LoanRepaymentStatus.PAST_DUE,
                LoanRepaymentStatus.DUE
        ).contains(loanStatus);
    }

    private BigDecimal resolveOutstandingInterestForInterestOnlyUpdate(
            LoanRepaymentScheduleModel schedule,
            LocalDate businessDate) {
        if (usesContractualOutstandingInterest(schedule, businessDate)) {
            return defaultIfNull(schedule.getInterest())
                    .subtract(defaultIfNull(schedule.getInterestPaid()))
                    .max(BigDecimal.ZERO);
        }
        return defaultIfNull(schedule.getInterestAccrued()).max(BigDecimal.ZERO);
    }

    private void updateAndStoreLoanRequest(UUID loanRequestId, LoanStatus status, LoanActivityState loanActivityState,
            UserProfileDto userProfileDto) {
        LoanRequestModel loanRequestModel = loanRequestRepository
                .findByRequestIdAndStatus(loanRequestId, LoanStatus.PENDING_APPROVAL).stream().findFirst()
                .orElseThrow(() -> new LoanLiquidationException("Request with this request id: "
                        + loanRequestId + " has either been closed or approved already", HttpStatus.BAD_REQUEST));

        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        loanRequestModel.setStatus(status);
        loanRequestModel.setApplicationStage(loanActivityState);
        loanRequestModel.setReviewer(reviewerFullName);
        loanRequestModel.setReviewedById(userProfileDto.getId());
        loanRequestModel.setRequestStatus(RequestStatusEnum.INACTIVE);
        loanRequestModel.setLastModifiedById(userProfileDto.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        loanRequestModel.setLastModifiedBy(reviewerFullName);
        loanRequestRepository.save(loanRequestModel);
    }

    private void validateThatUserHasTheRightAuthority(UserProfileDto userProfileDto, boolean isARequest) {

        if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
            return;
        }

        if (isARequest) {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(LIQUIDATION_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        } else {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(REVIEW_LIQUIDATION_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        }

        throw new LoanLiquidationException("Access denied: insufficient permissions for this operation",
                HttpStatus.FORBIDDEN);
    }

//    private LoanModel getDisbursedLoan(UUID loanId) {
//        return loanRepository.findByLoanIdAndStatus(loanId, LoanStatus.DISBURSED)
//                .orElseThrow(() -> new LoanLiquidationException(
//                        "Loan has not been disbursed and as such cannot be liquidated", HttpStatus.BAD_REQUEST));
//    }

    private LoanModel getDisbursedLoan(UUID loanId) {
        LoanModel loan = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new LoanLiquidationException(
                        "Loan with loan id: " + loanId + " does not exist",
                        HttpStatus.BAD_REQUEST));
        
        if (!Arrays.asList(LoanStatus.DISBURSED, LoanStatus.EXPIRED).contains(loan.getStatus())) {
            throw new LoanLiquidationException(
                    "Loan is neither disbursed nor expired and cannot be liquidated. Current loan status: " + loan.getStatus(),
                    HttpStatus.BAD_REQUEST);
        }
        
        return loan;
    }

    private LoanLiquidationModel getLoanLiquidationModel(UUID loanRequestId) {
        return loanLiquidationRepository.findByLoanRequestIdAndStatus(loanRequestId, LiquidationStatus.PENDING_APPROVAL)
                .orElseThrow(() -> new LoanLiquidationException("There is no liquidation request pending for this loan",
                        HttpStatus.BAD_REQUEST));
    }

    private void validatePendingApproval(LoanLiquidationRequestDto loanLiquidationRequestDto,
            LiquidationEvent loanLiquidationEvent) {
        validatePendingApproval(loanLiquidationRequestDto.getLoanId(), loanLiquidationEvent);
    }

    private void validatePendingApproval(UUID loanId, LiquidationEvent loanLiquidationEvent) {
        Optional<LoanLiquidationModel> loanLiquidationModel = loanLiquidationRepository
                .findByLoanIdAndStatusAndLiquidationEvent(loanId,
                        LiquidationStatus.PENDING_APPROVAL, loanLiquidationEvent);

        if (loanLiquidationModel.isPresent()) {
            throw new LoanLiquidationException(
                    String.format("A %s loan request for this loan is still pending approval",
                            loanLiquidationEvent.name().replace("_", " ").toLowerCase()),
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void validateOutstandingBalance(LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        if (loanOutstandingBalanceDto.getTotalOutstandingAmountOwed().compareTo(BigDecimal.ZERO) == 0) {
            throw new LoanLiquidationException("Customer has no outstanding loan amount", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateThatPrepaymentAmountIsValid(BigDecimal prepaymentAmount, BigDecimal totalOutstandingBalance,
            LiquidationEvent liquidationEvent) {

        if (liquidationEvent.equals(LiquidationEvent.FULL_LIQUIDATION)) {

            if (prepaymentAmount.compareTo(totalOutstandingBalance) != 0) {
                throw new LoanLiquidationException("Prepayment amount must be equal to the total outstanding balance",
                        HttpStatus.BAD_REQUEST);
            }
        } else if (liquidationEvent.equals(LiquidationEvent.PARTIAL_LIQUIDATION)) {
            if (prepaymentAmount.compareTo(totalOutstandingBalance) == 0) {
                throw new LoanLiquidationException("Prepayment amount is equal to outstanding balance. " +
                        "If your intention is full liquidation, kindly use the full liquidation process ",
                        HttpStatus.BAD_REQUEST);
            } else if (prepaymentAmount.compareTo(totalOutstandingBalance) > 0) {
                throw new LoanLiquidationException(
                        "Prepayment amount cannot be more the loan's total outstanding balance.",
                        HttpStatus.BAD_REQUEST);
            }
        }
    }

    private LoanModel getLoan(UUID loanId) {
        return loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException(String.format("Loan with loanId: %s is not found.", loanId)));
    }

    private ResponseBodyWrapperDto<String> automaticallyApproveLoanLiquidation(RequestReviewDto requestReviewDto,
            LiquidationEvent liquidationEvent) {

        if (liquidationEvent.equals(LiquidationEvent.FULL_LIQUIDATION) || liquidationEvent.equals(LiquidationEvent.OVERDRAW_LIQUIDATION)) {

            return reviewFullLoanLiquidation(requestReviewDto);
        } else {
            return reviewPartialLoanLiquidation(requestReviewDto);
        }

    }


    private void validateThatCustomerCanLiquidateLoan(LoanModel loan,
            LoanOutstandingBalanceDto loanOutstandingBalanceDto, BigDecimal prepaymentAmount) {

        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                .fetchAccountDetails(loan.getRepaymentAcct(),
                        CommonUtil.prependBearerToAccessToken(getCurrentUserToken()));

        BigDecimal availableBalance = Optional.ofNullable(accountDetails.getBody())
                .map(body -> {
                    if (body.getValue() == null || body.getValue().getAvailableBalance() == null) {
                        throw new AccountOperationException(body.getErrorMessage(),
                                HttpStatus.UNPROCESSABLE_ENTITY);
                    }
                    return body.getValue().getAvailableBalance();
                })
                .orElseThrow(() -> new AccountOperationException("Unable to fetch account balance",
                        HttpStatus.UNPROCESSABLE_ENTITY));

        if (availableBalance.compareTo(BigDecimal.ONE) < 0) {
            throw new LoanLiquidationException("Invalid account balance", HttpStatus.BAD_REQUEST);
        }

        BigDecimal minBalance = Optional.ofNullable(accountDetails.getBody())
                .map(body -> body.getValue().getMinBalance())
                .orElse(BigDecimal.ZERO);

        availableBalance = availableBalance.subtract(minBalance);

        if (availableBalance.compareTo(prepaymentAmount) < 0) {
            throw new LoanLiquidationException("Customer has insufficient balance to liquidate loan",
                    HttpStatus.BAD_REQUEST);
        }

        // if (loanOutstandingBalanceDto.isAScheduledRepaymentDue()) {
        // throw new LoanLiquidationException("Customer still has some scheduled
        // repayments that have not been made", HttpStatus.BAD_REQUEST);
        // } else if (loanOutstandingBalanceDto.isAScheduledRepaymentLate()) {
        // throw new LoanLiquidationException("Customer still has some pending payments
        // associated with the loan", HttpStatus.BAD_REQUEST);
        // }
    }

    void validateBulkLiquidationFunding(LoanModel loan,
            LoanOutstandingBalanceDto loanOutstandingBalanceDto, BigDecimal prepaymentAmount) {
        validateThatCustomerCanLiquidateLoan(loan, loanOutstandingBalanceDto, prepaymentAmount);
    }

    private LoanLiquidationModel buildLoanLiquidationModel(LoanModel loanModel,
            LoanOutstandingBalanceDto loanOutstandingBalanceDto,
            UserProfileDto userProfileDto, LoanLiquidationRequestDto loanLiquidationRequestDto,
            LiquidationEvent liquidationEvent, UUID loanRequestId) {
        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        return buildLoanLiquidationModel(loanModel, loanOutstandingBalanceDto, creatorFullName, userProfileDto.getId(),
                loanLiquidationRequestDto, liquidationEvent, loanRequestId);
    }

    private LoanLiquidationModel buildLoanLiquidationModel(LoanModel loanModel,
            LoanOutstandingBalanceDto loanOutstandingBalanceDto,
            String creatorFullName, UUID creatorId, LoanLiquidationRequestDto loanLiquidationRequestDto,
            LiquidationEvent liquidationEvent, UUID loanRequestId) {

        LoanLiquidationModel loanLiquidationModel = new LoanLiquidationModel();
        loanLiquidationModel.setLoanId(loanModel.getLoanId());
        loanLiquidationModel.setLiquidationEvent(liquidationEvent);
        loanLiquidationModel.setCreatedBy(creatorFullName);
        loanLiquidationModel.setCreatedByUserId(creatorId);
        loanLiquidationModel.setStatus(LiquidationStatus.PENDING_APPROVAL);
        loanLiquidationModel.setDateCreated(LocalDateTime.now());
        loanLiquidationModel.setPrincipal(loanModel.getPrincipal());
        loanLiquidationModel.setPrepaymentAmount(loanLiquidationRequestDto.getPrepaymentAmount());
        loanLiquidationModel.setAccruedPenalty(loanOutstandingBalanceDto.getTotalOutstandingPenalty());
        loanLiquidationModel.setAccruedInterest(loanOutstandingBalanceDto.getTotalInterestAccrued());
        loanLiquidationModel.setOutstandingPrincipal(loanOutstandingBalanceDto.getTotalPrincipalOwed());
        loanLiquidationModel.setReason(loanLiquidationRequestDto.getReason());
        loanLiquidationModel.setNotifyCustomer(loanLiquidationRequestDto.isShouldNotifyCustomer());
        loanLiquidationModel.setTotalOutstandingLoanAmount(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());
        loanLiquidationModel.setLoanRequestId(loanRequestId);
        loanLiquidationModel.setIsPrincipalRepayment(loanLiquidationRequestDto.getIsPrincipalRepayment());
        loanLiquidationModel.setAllocationType(
                loanLiquidationRequestDto.getAllocationType() == null
                        ? PartialLiquidationAllocationType.DEFAULT_ORDERED
                        : loanLiquidationRequestDto.getAllocationType());
        return loanLiquidationModel;
    }

    private boolean isPrincipalOutstandingOnly(LoanLiquidationModel loanLiquidationModel) {
        return PartialLiquidationAllocationType.PRINCIPAL_OUTSTANDING_ONLY
                .equals(loanLiquidationModel.getAllocationType());
    }

    private LoanRequestModel buildAndPersistLoanRequestModel(LoanModel loanModel, UserProfileDto userProfileDto,
            LoanRequestType loanRequestType) {

        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        return buildAndPersistLoanRequestModel(loanModel, creatorFullName, userProfileDto.getId(), loanRequestType);
    }

    private LoanRequestModel buildAndPersistLoanRequestModel(LoanModel loanModel, String creatorFullName,
            UUID creatorId, LoanRequestType loanRequestType) {
        LoanRequestModel loanRequestModel = modelMapper.map(loanModel, LoanRequestModel.class);
        loanRequestModel.setRequestId(null);
        loanRequestModel.setLoanRequestType(loanRequestType);
        loanRequestModel.setCreatedBy(creatorFullName);
        loanRequestModel.setCreatedById(creatorId);
        loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
        loanRequestModel.setIsLoanRequest(true);
        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
        loanRequestModel.setLastModifiedBy(creatorFullName);
        loanRequestModel.setLastModifiedById(creatorId);
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        return loanRequestRepository.save(loanRequestModel);
    }

    @Transactional(rollbackFor = Exception.class)
    LoanLiquidationModel createLiquidationRequestForBulkApproval(LoanLiquidationRequestUploadModel uploadModel) {
        LoanModel loan = getDisbursedLoan(uploadModel.getLoanId());
        if (loan.getIsMoratoriumReq() && loan.getMoratoriumType() == null) {
            loan.setMoratoriumType(MoratoriumTypeEnum.Principal_and_interest);
        }

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan, true);
        validateOutstandingBalance(loanOutstandingBalanceDto);
        validatePendingApproval(uploadModel.getLoanId(), uploadModel.getLiquidationType());
        validateThatPrepaymentAmountIsValid(uploadModel.getLiquidationAmount(),
                loanOutstandingBalanceDto.getTotalOutstandingAmountOwed(), uploadModel.getLiquidationType());

        String creatorFullName = uploadModel.getCreatedBy() != null && !uploadModel.getCreatedBy().isBlank()
                ? uploadModel.getCreatedBy()
                : "Bulk Liquidation Upload";
        UUID creatorId = uploadModel.getCreatedById();

        LoanRequestType loanRequestType = uploadModel.getLiquidationType() == LiquidationEvent.PARTIAL_LIQUIDATION
                ? LoanRequestType.PARTIAL_LIQUIDATION
                : LoanRequestType.FULL_LIQUIDATION;

        LoanRequestModel loanRequestModel = buildAndPersistLoanRequestModel(loan, creatorFullName, creatorId,
                loanRequestType);

        LoanLiquidationRequestDto requestDto = new LoanLiquidationRequestDto();
        requestDto.setLoanId(uploadModel.getLoanId());
        requestDto.setPrepaymentAmount(uploadModel.getLiquidationAmount());
        requestDto.setReason(uploadModel.getLiquidationJustification());
        requestDto.setShouldNotifyCustomer(Boolean.TRUE.equals(uploadModel.getNotifyCustomer()));
        requestDto.setIsPrincipalRepayment(false);

        LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanOutstandingBalanceDto,
                creatorFullName, creatorId, requestDto, uploadModel.getLiquidationType(),
                loanRequestModel.getRequestId());

        return loanLiquidationRepository.save(liquidationModel);
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    private RepaidAmountsDto processPayment(LoanOutstandingBalanceDto loanOutstandingBalanceDto, LoanModel loan,
                                            boolean isPartialLoan, LoanLiquidationModel loanLiquidationModel, AuditMetaInfoDto auditMetaInfoDto,
                                            String liquidationType) {

        LocalDate businessDate = CommonUtil.businessDate(camsService);
        BigDecimal totalPenalty = loanOutstandingBalanceDto.getTotalOutstandingPenalty();
        BigDecimal totalInterestAccrued = loanOutstandingBalanceDto.getTotalInterestAccrued();
        BigDecimal totalPrincipalOwed = loanOutstandingBalanceDto.getTotalPrincipalOwed();

        BigDecimal remainingPrepaymentAmount = loanLiquidationModel.getPrepaymentAmount();

        if (isPartialLoan) {

            PartialLiquidationAllocationType allocationType =
                    loanLiquidationModel.getAllocationType() == null
                            ? PartialLiquidationAllocationType.DEFAULT_ORDERED
                            : loanLiquidationModel.getAllocationType();

            switch (allocationType) {
                case PRINCIPAL_OUTSTANDING_ONLY -> {
                    totalInterestAccrued = BigDecimal.ZERO;
                    BigDecimal principalPenaltyPortion = calculatePrincipalPortionOfOutstandingPenalty(
                            loanOutstandingBalanceDto.getLoanRepaymentSchedule(), businessDate);
                    totalPenalty = remainingPrepaymentAmount.min(principalPenaltyPortion);
                    remainingPrepaymentAmount = remainingPrepaymentAmount.subtract(totalPenalty).max(BigDecimal.ZERO);
                    totalPrincipalOwed = remainingPrepaymentAmount.min(totalPrincipalOwed);
                }

                case INTEREST_OUTSTANDING_ONLY -> {
                    BigDecimal interestPenaltyPortion = calculateInterestPortionOfOutstandingPenalty(
                            loanOutstandingBalanceDto.getLoanRepaymentSchedule(), businessDate);
                    totalPenalty = remainingPrepaymentAmount.min(interestPenaltyPortion);
                    remainingPrepaymentAmount = remainingPrepaymentAmount.subtract(totalPenalty).max(BigDecimal.ZERO);
                    totalInterestAccrued = remainingPrepaymentAmount.min(totalInterestAccrued);
                    totalPrincipalOwed = BigDecimal.ZERO;
                }

                case DEFAULT_ORDERED -> {
                    totalPenalty = remainingPrepaymentAmount.min(totalPenalty);
                    remainingPrepaymentAmount = remainingPrepaymentAmount.subtract(totalPenalty).max(BigDecimal.ZERO);

                    totalInterestAccrued = remainingPrepaymentAmount.min(totalInterestAccrued);
                    remainingPrepaymentAmount = remainingPrepaymentAmount.subtract(totalInterestAccrued).max(BigDecimal.ZERO);

                    totalPrincipalOwed = remainingPrepaymentAmount.min(totalPrincipalOwed);
                }
            }

        }

        ProductResponseDto productResponseDto;
        try {
            productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

        } catch (NotFoundException ex) {
            log.error("Error while retrieving product details: {}", ex.getMessage());
            throw new NotFoundException("Product with product id: " + loan.getProductId() + " not found");
        }

        String debitAccountNumber = loan.getRepaymentAcct();

        try {
            return postPaymentJournals(totalPenalty, totalInterestAccrued, totalPrincipalOwed, loan, productResponseDto,
                    debitAccountNumber, auditMetaInfoDto, liquidationType, loanLiquidationModel);
        } catch (Exception ex) {
            handlePaymentError(ex, loan);
        }

        return new RepaidAmountsDto();
    }

    private RepaidAmountsDto postPaymentJournals(BigDecimal totalPenalty, BigDecimal totalInterestAccrued,
                                                 BigDecimal totalPrincipalOwed,
                                                 LoanModel loan, ProductResponseDto productResponseDto, String debitAccountNumber,
                                                 AuditMetaInfoDto auditMetaInfoDto, String liquidationType, LoanLiquidationModel loanLiquidationModel) {

        RepaidAmountsDto repaidAmountsDto = new RepaidAmountsDto();

        postPaymentJournal(totalPenalty, totalInterestAccrued, totalPrincipalOwed, loan, productResponseDto,
                debitAccountNumber, auditMetaInfoDto, repaidAmountsDto, liquidationType, loanLiquidationModel);

        return repaidAmountsDto;
    }

    private void postPaymentJournal(BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed,
                                    LoanModel loan, ProductResponseDto productResponseDto,
                                    String debitAccountNumber, AuditMetaInfoDto auditMetaInfoDto, RepaidAmountsDto repaidAmountsDto,
                                    String liquidationType, LoanLiquidationModel loanLiquidationModel) {

        try {
            TransactionJournalDto transactionJournalDto = buildCustomerJournalDto(totalPenalty, interestAccrued,
                    principalOwed,
                    debitAccountNumber, loan, auditMetaInfoDto, productResponseDto, repaidAmountsDto, liquidationType, loanLiquidationModel);
            journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);

            log.info("LoanLiquidationService | processed loan liquidation journal posting successfully | {}",
                    journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("LoanLiquidationService | Error processing loan liquidation journal posting", e);
            throw e;
        }
    }

    private TransactionJournalDto buildCustomerJournalDto(BigDecimal totalPenalty, BigDecimal interestAccrued,
                                                          BigDecimal principalOwed, String debitAccountNumber, LoanModel loan,
                                                          AuditMetaInfoDto auditMetaInfoDto, ProductResponseDto productResponseDto, RepaidAmountsDto repaidAmountsDto,
                                                          String liquidationType, LoanLiquidationModel loanLiquidationModel) {

        log.info("Entering buildCustomerJournalDto method");

        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        BigDecimal totalDebitAmount = BigDecimal.ZERO;

        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
            totalDebitAmount = totalDebitAmount.add(totalPenalty);
            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntries(),
                    AccountEventEnum.PenaltyRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional.get();

            // CustomerJournalDto.DebitEntries debitEntry =
            // CustomerJournalDto.DebitEntries.builder()
            // .debitAccountNumber(debitAccountNumber)
            // .debitNarration(String.format("%s | Loan ID [%s]",
            // AccountEventEnum.PenaltyRepayment, loan.getLoanId()))
            // .debitAmount(interestAccrued.doubleValue())
            // .build();
            //
            //// debitEntries.add(debitEntry);

            // TODO: Verify from Bayo how this multiple credit thing works
            accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(String.format("%s - %s - Loan: %s - Loan Ref: %s",
                                    AccountEventEnum.PenaltyRepayment, liquidationType, loan.getProductName(),
                                    loan.getLoanAccount()))
                            .creditAmount(roundBigDecimalAmount(totalPenalty))
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

            repaidAmountsDto.setRepaidPenalty(totalPenalty);
        }

        if (interestAccrued.compareTo(BigDecimal.ZERO) > 0) {
            totalDebitAmount = totalDebitAmount.add(interestAccrued);
            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntries(),
                    AccountEventEnum.InterestRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional
                    .orElseThrow(() -> new IllegalStateException("Missing accounting entry for InterestRepayment"));

            // CustomerJournalDto.DebitEntries debitEntry =
            // CustomerJournalDto.DebitEntries.builder()
            // .debitAccountNumber(debitAccountNumber)
            // .debitNarration(String.format("%s | Loan ID [%s]",
            // AccountEventEnum.InterestRepayment, loan.getLoanId()))
            // .debitAmount(interestAccrued.doubleValue())
            // .build();
            //
            //// debitEntries.add(debitEntry);

            // TODO: Verify from Bayo how this multiple credit thing works
            accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(String.format("%s - %s -Loan: %s - Loan Ref: %s",
                                    AccountEventEnum.InterestRepayment, liquidationType, loan.getProductName(),
                                    loan.getLoanAccount()))
                            .creditAmount(roundBigDecimalAmount(interestAccrued))
                            .build();
                    creditEntries.add(creditEntry);
                }
            });

            repaidAmountsDto.setRepaidInterest(interestAccrued);
        }

        if (principalOwed.compareTo(BigDecimal.ZERO) > 0) {
            totalDebitAmount = totalDebitAmount.add(principalOwed);
            // CustomerJournalDto.DebitEntries debitEntry =
            // CustomerJournalDto.DebitEntries.builder()
            // .debitAccountNumber(debitAccountNumber)
            // .debitNarration(String.format("%s | Loan ID [%s]",
            // AccountEventEnum.PrincipalRepayment, loan.getLoanId()))
            // .debitAmount(principalOwed.doubleValue())
            // .build();

            // debitEntries.add(debitEntry);

            TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                    .creditAccountNumber(loan.getLoanAccount())
                    .creditNarration(
                            String.format("%s - %s -Loan: %s - Loan Ref: %s", AccountEventEnum.PrincipalRepayment,
                                    liquidationType, loan.getProductName(), loan.getLoanAccount()))
                    .creditAmount(roundBigDecimalAmount(principalOwed))
                    .build();
            creditEntries.add(creditEntry);

            repaidAmountsDto.setRepaidPrincipal(principalOwed);
        }

        auditMetaInfoDto.setDebitAccountLedgers(debitAccountNumber);

        String commaSeparatedCreditAccounts = creditEntries.stream()
                .map(TransactionJournalDto.CreditEntries::getCreditAccountNumber)
                .collect(Collectors.joining(","));

        auditMetaInfoDto.setCreditAccountLedgers(commaSeparatedCreditAccounts);

        if (totalDebitAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("No valid amounts to post for liquidation");
        }

        TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                .debitAccountNumber(debitAccountNumber)
                .debitNarration(String.format("%s - Loan: %s - Loan Ref: %s", liquidationType, loan.getProductName(),
                        loan.getLoanAccount()))
                .debitAmount(roundBigDecimalAmount(totalDebitAmount))
                .build();

        int transactionCategory = FULL_LOAN_OVERDRAWING.equals(liquidationType)
                ? TRANSACTION_CATEGORY_SYSTEM
                : TRANSACTION_CATEGORY;

        log.info("Transaction category  {}", transactionCategory);

        log.info("Liquidation type: {}", liquidationType);

        return TransactionJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loanLiquidationModel.getCreatedBy())
                .approvedBy(loanLiquidationModel.getReviewedBy())
                .transactionCategory(transactionCategory)
                .loanContractId(loan.getLoanId().toString())
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loan.getInitiatorBranch())
                .approvedByBranchCode(loan.getReviewerBranch())
                .thirdPartySource(SYSTEM_NAME)
                .currencyCode(loan.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .initiatedDate(getUTCDateTimeStamp())
                .valueDate(CommonUtil.businessDate(camsService).toString())
                .creditEntries(creditEntries)
                .debitEntries(List.of(debitEntry))
                .build();
    }

    private void handlePaymentError(Exception ex, LoanModel loan) {

        log.error("LoanLiquidationService | Error paying for loan ID [{}]", loan.getLoanId(), ex);
        String extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
        throw new LoanLiquidationException(
                String.format("Oops! We encountered an error while paying for this loan ID - %s", extraErrorMessage),
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private void persistLoanRepaymentSchedule(LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        for (LoanRepaymentScheduleModel model : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            for (OutstandingBalPaidPerScheduleDto obpps : loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList()) {
                if (model.getId().equals(obpps.getScheduleId())) {
                    BigDecimal totalAmountPaid = model.getInterestPaid() != null ? model.getInterestPaid() : BigDecimal.ZERO;
                    model.setTotalAmountPaid(totalAmountPaid.add(obpps.getTotalAmountPaid()));
                    BigDecimal currentInterestPaid = model.getInterestPaid() != null ? model.getInterestPaid() : BigDecimal.ZERO;
                    BigDecimal obppsInterestPaid = obpps.getInterestPaid() != null ? obpps.getInterestPaid() : BigDecimal.ZERO;
                    BigDecimal currentPrincipalPaid = model.getPrincipalPaid() != null ? model.getPrincipalPaid() : BigDecimal.ZERO;
                    model.setInterestPaid(currentInterestPaid.add(obppsInterestPaid));
                    model.setPrincipalPaid(currentPrincipalPaid.add(obpps.getPrincipalPaid()));
                    model.setPaymentStatus(obpps.getPaymentStatus());
                    BigDecimal currentPenaltyPaid = model.getPenaltyPaid() != null ? model.getPenaltyPaid() : BigDecimal.ZERO;
                    BigDecimal obppsPenaltyPaid = obpps.getPenaltyPaid() != null ? obpps.getPenaltyPaid() : BigDecimal.ZERO;
                    model.setPenaltyPaid(currentPenaltyPaid.add(obppsPenaltyPaid));
                    model.setTotalAmountPaid(model.getPrincipalPaid().add(model.getInterestPaid()));
                    model.setDateFullyPaid(LocalDate.now());
                    break;
                }
            }

        }
        loanRepaymentScheduleRepository.saveAll(loanOutstandingBalanceDto.getLoanRepaymentSchedule());

    }



    private void persistLoanRepaymentScheduleForFullLiquidation(LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        Map<UUID, OutstandingBalPaidPerScheduleDto> paidPerScheduleById = new HashMap<>();
        for (OutstandingBalPaidPerScheduleDto obpps : loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList()) {
            if (obpps.getScheduleId() != null && !paidPerScheduleById.containsKey(obpps.getScheduleId())) {
                paidPerScheduleById.put(obpps.getScheduleId(), obpps);
            }
        }

        for (LoanRepaymentScheduleModel model : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            OutstandingBalPaidPerScheduleDto obpps = paidPerScheduleById.get(model.getId());
            if (obpps != null) {
                BigDecimal currentInterestPaid = model.getInterestPaid() != null ? model.getInterestPaid() : BigDecimal.ZERO;
                BigDecimal obppsPrincipalPaid = obpps.getPrincipalPaid() != null ? obpps.getPrincipalPaid() : BigDecimal.ZERO;
                BigDecimal currentPrincipalPaid = model.getPrincipalPaid() != null ? model.getPrincipalPaid() : BigDecimal.ZERO;
                BigDecimal obppsInterestPaid = obpps.getInterestPaid() != null ? obpps.getInterestPaid() : BigDecimal.ZERO;
                model.setInterestPaid(currentInterestPaid.add(obppsInterestPaid));
                model.setPrincipalPaid(currentPrincipalPaid.add(obppsPrincipalPaid));
                model.setPaymentStatus(obpps.getPaymentStatus());
                BigDecimal currentPenaltyPaid = model.getPenaltyPaid() != null ? model.getPenaltyPaid() : BigDecimal.ZERO;
                BigDecimal obppsPenaltyPaid = obpps.getPenaltyPaid() != null ? obpps.getPenaltyPaid() : BigDecimal.ZERO;
                model.setPenaltyPaid(currentPenaltyPaid.add(obppsPenaltyPaid));
//                model.setTotalAmountPaid(model.getPrincipalPaid().add(model.getInterestPaid()).add(model.getPenaltyPaid()));
                model.setTotalAmountPaid(model.getPrincipalPaid().add(model.getInterestPaid()));
                model.setDateFullyPaid(LocalDate.now());
            }
        }

        List<LoanRepaymentScheduleModel> model1 =  loanOutstandingBalanceDto.getLoanRepaymentSchedule();

        loanRepaymentScheduleRepository.saveAll(loanOutstandingBalanceDto.getLoanRepaymentSchedule());
    }


    private BigDecimal calculateTotalLiquidationAmount(RepaidAmountsDto repaidAmountsDto) {
        if (repaidAmountsDto == null) return BigDecimal.ZERO;

        return Optional.ofNullable(repaidAmountsDto.getRepaidPrincipal()).orElse(BigDecimal.ZERO)
                .add(Optional.ofNullable(repaidAmountsDto.getRepaidInterest()).orElse(BigDecimal.ZERO))
                .add(Optional.ofNullable(repaidAmountsDto.getRepaidPenalty()).orElse(BigDecimal.ZERO));
    }

    private void sendLoanLiquidationApprovalNotification(
            LoanModel loan,
            RepaidAmountsDto repaidAmountsDto,
            BigDecimal remainingOutstandingBalance,
            LiquidationEvent type,
            List<LoanRepaymentScheduleDto> repaymentSchedule) {

        BigDecimal liquidationAmount = calculateTotalLiquidationAmount(repaidAmountsDto);

        LoanLiquidationNotificationDto dto =
                LoanLiquidationNotificationDto.builder()
                        .loanId(loan.getLoanId())
                        .facilityAccountNumber(loan.getLoanAccount())
                        .customerName(loan.getCustomerName())
                        .customerEmails(loan.getEmails())
                        .relationshipOfficerEmail(loan.getRelationshipOfficerEmail())
                        .relationshipOfficerName(loan.getRelationshipOfficerName())
                        .facilityType(loan.getProductName())
                        .liquidationAmount(liquidationAmount)
                        .outstandingBalance(remainingOutstandingBalance)
                        .liquidationDate(LocalDate.now())
                        .liquidationType(type)
                        .repaymentSchedule(repaymentSchedule)
                        .build();

        emailNotificationService.sendLoanLiquidationNotification(dto, loan);
    }


    public void updateRepaymentScheduleWithPaidAmountsForInterest(
            List<LoanRepaymentScheduleModel> schedules,
            RepaidAmountsDto repaidAmountsDto,
            UserProfileDto userProfileDto
    ) {
        LocalDate businessDate = CommonUtil.businessDate(camsService);

        BigDecimal remainingPenalty = repaidAmountsDto == null ? BigDecimal.ZERO : defaultIfNull(repaidAmountsDto.getRepaidPenalty());
        BigDecimal remainingInterest = repaidAmountsDto == null ? BigDecimal.ZERO : defaultIfNull(repaidAmountsDto.getRepaidInterest());
        BigDecimal totalRepaidForScheduleUpdate = remainingPenalty.add(remainingInterest);

        if (totalRepaidForScheduleUpdate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new LoanLiquidationException("Remaining repayment must be greater than zero", HttpStatus.BAD_REQUEST);
        }

        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LocalDateTime now = LocalDateTime.now();
        List<LoanRepaymentScheduleModel> softDeleted = new ArrayList<>();
        List<LoanRepaymentScheduleModel> replacements = new ArrayList<>();

        for (LoanRepaymentScheduleModel schedule : schedules) {

            // Exit early if no more money to apply
            if (remainingPenalty.compareTo(BigDecimal.ZERO) <= 0 && remainingInterest.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            BigDecimal outstandingInterest = resolveOutstandingInterestForInterestOnlyUpdate(schedule, businessDate);
            if (outstandingInterest.compareTo(BigDecimal.ZERO) <= 0
                    && remainingInterest.compareTo(BigDecimal.ZERO) > 0
                    && remainingPenalty.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal interestAccrued = defaultIfNull(schedule.getInterestAccrued());
            BigDecimal interestPaid = defaultIfNull(schedule.getInterestPaid());
            BigDecimal totalAmountPaid = defaultIfNull(schedule.getTotalAmountPaid());
            BigDecimal totalAmount = defaultIfNull(schedule.getTotalAmount());
            BigDecimal penaltyPaid = defaultIfNull(schedule.getPenaltyPaid());
            boolean atLeastAPaymentWasMadeForThisSchedule = false;

            if (remainingPenalty.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal penaltyToApply = remainingPenalty.min(calculateInterestPortionOfOutstandingPenalty(schedule));
                if (penaltyToApply.compareTo(BigDecimal.ZERO) > 0) {
                    penaltyPaid = penaltyPaid.add(penaltyToApply);
                    totalAmountPaid = totalAmountPaid.add(penaltyToApply);
                    remainingPenalty = remainingPenalty.subtract(penaltyToApply);
                    atLeastAPaymentWasMadeForThisSchedule = true;
                }
            }

            if (remainingInterest.compareTo(BigDecimal.ZERO) > 0 && outstandingInterest.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal amountToApply = remainingInterest.min(outstandingInterest);
                interestPaid = interestPaid.add(amountToApply);
                totalAmountPaid = totalAmountPaid.add(amountToApply);
                remainingInterest = remainingInterest.subtract(amountToApply);
                if (usesContractualOutstandingInterest(schedule, businessDate)) {
                    interestAccrued = defaultIfNull(schedule.getInterest())
                            .subtract(interestPaid)
                            .max(BigDecimal.ZERO);
                } else {
                    interestAccrued = outstandingInterest.subtract(amountToApply).max(BigDecimal.ZERO);
                }
                atLeastAPaymentWasMadeForThisSchedule = true;
            }

            if (!atLeastAPaymentWasMadeForThisSchedule) {
                continue;
            }

            LoanRepaymentScheduleModel replacement = copyRepaymentScheduleRowForNewVersion(schedule);
            replacement.setPenaltyPaid(penaltyPaid);
            replacement.setInterestPaid(interestPaid);
            replacement.setInterestAccrued(interestAccrued);
            replacement.setTotalAmountPaid(totalAmountPaid);

            if ((totalAmountPaid.compareTo(totalAmount) >= 0)
                    && (penaltyPaid.compareTo(defaultIfNull(schedule.getPenalty())) >= 0)) {
                replacement.setPaymentStatus(LoanRepaymentStatus.PAID);
                replacement.setDateFullyPaid(LocalDate.now());
            } else {
                replacement.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
                replacement.setDateFullyPaid(schedule.getDateFullyPaid());
            }

            updateDerivedOutstandingBalances(replacement);

            replacement.setCreatedBy(reviewerFullName);
            replacement.setCreatedById(userProfileDto.getId());
            replacement.setDateCreated(now);
            replacement.setLastModifiedBy(reviewerFullName);
            replacement.setLastModifiedById(userProfileDto.getId());
            replacement.setLastModifiedDate(now);
            replacement.setDeleted(false);

            schedule.setDeleted(true);
            schedule.setDeletedDate(now);
            schedule.setDeletedById(userProfileDto.getId());
            schedule.setDeleteBy(reviewerFullName);
            schedule.setLastModifiedBy(reviewerFullName);
            schedule.setLastModifiedById(userProfileDto.getId());
            schedule.setLastModifiedDate(now);

            softDeleted.add(schedule);
            replacements.add(replacement);
        }

        if (!softDeleted.isEmpty()) {
            loanRepaymentScheduleRepository.saveAll(softDeleted);
            loanRepaymentScheduleRepository.saveAll(replacements);
        } else if (totalRepaidForScheduleUpdate.compareTo(BigDecimal.ZERO) > 0) {
            throw new LoanLiquidationException(
                    "Interest-only liquidation did not update any repayment schedule rows. "
                            + "Verify past-due or accrued interest exists on unpaid installments.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Full row copy for a new schedule version (new PK). Does not copy soft-delete or audit fields from the prior row.
     */
    private LoanRepaymentScheduleModel copyRepaymentScheduleRowForNewVersion(LoanRepaymentScheduleModel source) {
        LoanRepaymentScheduleModel n = new LoanRepaymentScheduleModel();
        n.setDueDate(source.getDueDate());
        n.setScheduleStartDate(source.getScheduleStartDate());
        n.setDateFullyPaid(source.getDateFullyPaid());
        n.setGracePeriod(source.getGracePeriod());
        n.setTotalAmount(source.getTotalAmount());
        n.setPrincipal(source.getPrincipal());
        n.setInterest(source.getInterest());
        n.setFees(source.getFees());
        n.setPenalty(source.getPenalty());
        n.setPenaltyOnInterest(source.getPenaltyOnInterest());
        n.setPenaltyOnPrincipal(source.getPenaltyOnPrincipal());
        n.setTotalAmountPaid(source.getTotalAmountPaid());
        n.setPrincipalPaid(source.getPrincipalPaid());
        n.setInterestAccrued(source.getInterestAccrued());
        n.setFeesAccrued(source.getFeesAccrued());
        n.setInterestPaid(source.getInterestPaid());
        n.setFeesPaid(source.getFeesPaid());
        n.setTaxes(source.getTaxes());
        n.setTaxesPaid(source.getTaxesPaid());
        n.setPenaltyPaid(source.getPenaltyPaid());
        n.setOpeningPrincipalBalance(source.getOpeningPrincipalBalance());
        n.setOutstandingPrincipalBalance(source.getOutstandingPrincipalBalance());
        n.setPaymentStatus(source.getPaymentStatus());
        n.setLoanStatus(source.getLoanStatus());
        n.setTenantId(source.getTenantId());
        n.setLoanId(source.getLoanId());
        n.setLienId(source.getLienId());
        n.setCurrency(source.getCurrency());
        n.setPeriodsInDay(source.getPeriodsInDay());
        n.setDeferredInterest(source.getDeferredInterest());
        n.setOutstandingPenaltyBalance(source.getOutstandingPenaltyBalance());
        n.setOutstandingInterestBalance(source.getOutstandingInterestBalance());
        n.setTotalOutstandingBalance(source.getTotalOutstandingBalance());
        return n;
    }

    private BigDecimal defaultIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }


    private void validateInterestOnlyLiquidationAmount(
            BigDecimal totalOutstandingPenaltyAndInterest,
            BigDecimal repaymentAmount
    ) {

        log.info("totalOutstandingPenaltyAndInterest: {}", totalOutstandingPenaltyAndInterest);
        log.info("repaymentAmount: {}", repaymentAmount);
        if (repaymentAmount == null || repaymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new LoanLiquidationException("Repayment amount must be greater than zero", HttpStatus.BAD_REQUEST);
        }

//        BigDecimal totalOutstandingInterest = BigDecimal.ZERO;
//
//        for (LoanRepaymentScheduleModel schedule : schedules) {
//
//            BigDecimal interestAccrued = defaultIfNull(schedule.getInterestAccrued());
//            BigDecimal interestPaid = defaultIfNull(schedule.getInterestPaid());
//
//            BigDecimal outstandingInterest = interestAccrued.subtract(interestPaid);
//
//            if (outstandingInterest.compareTo(BigDecimal.ZERO) > 0) {
//                totalOutstandingInterest = totalOutstandingInterest.add(outstandingInterest);
//            }
//        }

        // Prevent overpayment
        if (repaymentAmount.compareTo(totalOutstandingPenaltyAndInterest) > 0) {

            throw new LoanLiquidationException(
                    String.format(
                            "Entered amount [%s] exceeds total outstanding penalty and interest [%s]. " +
                                    "Suggested maximum payable amount is [%s]",
                            repaymentAmount,
                            totalOutstandingPenaltyAndInterest,
                            totalOutstandingPenaltyAndInterest
                    )
                    ,HttpStatus.BAD_REQUEST
            );
        }
    }

}
