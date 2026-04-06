package co.peerless.seabaas.services;

import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.dms.CollateralDocumentsClient;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.tax.TaxDetailRetriever;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.corporate.services.CorporateLoanService;
import co.peerless.seabaas.dto.AccountingEntryDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanDetailDto;
import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.OutstandingBalPaidPerScheduleDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.ImpactedLedgerDto;
import co.peerless.seabaas.dto.request.LoanCheckerRequestDto;
import co.peerless.seabaas.dto.request.LoanModificationRequest;
import co.peerless.seabaas.dto.request.LoanRestructureRequestDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.ChargeResponseDto;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.LoanRestructureHistoryResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.dto.response.RestructuringLoanResponseDto;
import co.peerless.seabaas.dto.response.TaxResponseBodyDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.RestructuringStatus;
import co.peerless.seabaas.exceptions.AccountOperationException;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.LoanLiquidationException;
import co.peerless.seabaas.exceptions.LoanRestructuringException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import co.peerless.seabaas.model.lms.ChargeAndTaxModel;
import co.peerless.seabaas.model.lms.LoanAssetModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanRestructuring;
import co.peerless.seabaas.repository.lms.AdditionalFacilityDetailsRepo;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanAssetRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanRestructuringRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.convertModelToDto;
import static co.peerless.seabaas.util.CommonUtil.extractAccountLedger;
import static co.peerless.seabaas.util.CommonUtil.extractBranchCode;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

/**
 * Service class responsible for handling loan restructuring operations.
 * <p>
 * This service is responsible for restructuring loans based on changes in the borrower's financial
 * circumstances or other factors. Loan restructuring may include extending the repayment term,
 * adjusting the interest rate, modifying repayment amounts, or other adjustments to the loan
 * agreement.
 * </p>
 **/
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
    private final PropConfigs propConfigs;
    private final ChargeService chargeService;
    private final TaxDetailRetriever taxDetailRetriever;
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
    private final EmailNotificationService emailNotificationService;
    private final CamsService camsService;
//    @Autowired
//    private LoggerUtil log;

    @Transactional(rollbackFor = Exception.class)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanRestructuring(LoanRestructureRequestDto request) {

        try {

            UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

            validateThatUserHasTheRightAuthority(userProfileDto, true);

            request.validateRepaymentStartDate();
            request.validateBulletType();

            Optional<LoanRestructuring> LoanRestructureHistory = loanRestructuringRepository
                    .findByOldLoanIdAndStatus(request.getLoanId(), RestructuringStatus.PENDING);
            if (LoanRestructureHistory.isPresent()) {
                throw new LoanRestructuringException("There is a pending restructure request on this loan",
                        HttpStatus.BAD_REQUEST);
            }

            LoanModel oldLoan = getDisbursedLoan(request.getLoanId());

            if (request.getNewPrincipal().compareTo(request.getOutstandingBalance()) < 0) {
                throw new BadRequestException("New principal must be equal or greater than the outstanding balance");
            }
            ResponseBodyWrapperDto<LoanResponseBodyDto> loanCreationResp;
            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan, true);
            validateOutstandingBalance(request.getOutstandingBalance(), loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());
            if (request.getGenerateAccount() != null && !request.getGenerateAccount()) {
                LoanModificationRequest loanModificationRequest = builLoanModificationRequest(request, oldLoan);
                loanCreationResp = loanService.requestRestructuringModification(oldLoan.getLoanId(), loanModificationRequest);
                if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
                    commonUtil.logLoanActivities(userProfileDto.getId(), "INITIATED",
                            "Loan restructuring initiated by " + userProfileDto.getFirstname(), userProfileDto, "REVIEW",
                            loanActivityRepository);
                }
            } else {
                RequestBodyWrapperDto requestWrapper = buildLoanRequest(request, oldLoan);
                if (isACorporateLoan(oldLoan.getLoanTypeName())) {
                    loanCreationResp = corporateLoanService.createLoanRequest(requestWrapper);
                } else {
                    loanCreationResp = loanService.createLoan(requestWrapper);
                }
            }
            LoanRestructuring loanRestructuring = buildLoanRestructuringModel(request,
                    loanCreationResp.getData().getRequestId(), request.getLoanId(), userProfileDto,
                    loanOutstandingBalanceDto);
            loanRestructuringRepository.save(loanRestructuring);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, ""
                    , "", LocalDateTime.now(), "Request loan restructure", "", "", "", oldLoan.getLoanAccount(),
                    oldLoan.getPrincipal().toString(), oldLoan.getProductName(), oldLoan.getCustomerNumber(), oldLoan.getAcctNo(), httpServletRequest);

            return loanCreationResp;
        } catch (BadRequestException | LoanRestructuringException e) {
            log.error("An error occurred while requesting loan restructuring: {}", e.getMessage(), e);
            throw e; // Re-throw to ensure transaction rollback
        } catch (Exception e) {
            log.error("An unexpected error occurred while requesting loan restructuring: {}", e.getMessage(), e);
            throw new LoanRestructuringException("An unexpected error occurred while processing the loan restructuring request - " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR, e);
        }
    }


    private LoanModificationRequest builLoanModificationRequest(LoanRestructureRequestDto request, LoanModel oldLoan) {
        LoanModificationRequest loanModificationRequest = new LoanModificationRequest();
        LoanDto loanDto = modelMapper.map(oldLoan, LoanDto.class);
        loanDto.setPrincipal(request.getNewPrincipal());
        loanDto.setPreviousPrincipal(oldLoan.getPreviousPrincipal());
        loanDto.setBvn(oldLoan.getBvn());
        loanDto.setInterestValueScheduledDate(oldLoan.getInterestValueScheduledDate());
        loanDto.setInterestRate(request.getInterestRate());
        loanDto.setTenorValue(request.getTenorValue());
        loanDto.setTenorPeriod(request.getTenorPeriod());
        loanDto.setRepaymentFrequency(request.getRepaymentFrequency());
        loanDto.setRepaymentPattern(request.getRepaymentPattern());
        loanDto.setBulletType(request.getBulletType());
        loanDto.setCustomTenor(request.getCustomTenor());
        loanDto.setCustomTenorDuration(request.getCustomTenorDuration());
        loanDto.setDisburseDate(oldLoan.getDisburseDate());

        loanDto.setEmails(Collections.singletonList(oldLoan.getEmails()));

        if(request.getGenerateAccount()) {
            loanDto.setDisburseDate(new Timestamp(System.currentTimeMillis()));
        }
        LocalDate businessDate = CommonUtil.businessDate(camsService);
        if (request.getCustomStartDate() != null) {
            loanDto.setRepaymentStartDate(request.getCustomStartDate().toLocalDateTime().toLocalDate());
        } else {
            LocalDate repaymentStartDate = request.getRepaymentStartDate();
            // If repayment start date is in the past, adjust it to current month (business date month) with same day
            if (repaymentStartDate != null && repaymentStartDate.isBefore(businessDate)) {
                LocalDate adjustedDate = repaymentStartDate.withYear(businessDate.getYear())
                        .withMonth(businessDate.getMonthValue());
                loanDto.setRepaymentStartDate(adjustedDate);
            } else {
                loanDto.setRepaymentStartDate(repaymentStartDate);
            }
        }

        loanDto.setLoanRequestType(LoanRequestType.RESTRUCTURING);

        loanDto.setDisburseAmount(oldLoan.getDisburseAmount());
        loanDto.setIsSlab(request.getIsSlab());
        loanDto.setRepaymentDateRange(request.getRepaymentDateRange());
        List<LoanAssetModel> loanAssetModels = loanAssetRepository.findAllByLoanIdAndIsRequestFalse(request.getLoanId());
        loanModificationRequest.setCollateral(loanAssetModels);
        loanModificationRequest.setLoan(loanDto);
        return loanModificationRequest;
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

        LoanModel existingLoan = getDisbursedLoan(loanId);

        Optional<AdditionalFacilityDetailsModel> additionalFacilityDetailsModel = additionalFacilityDetailsRepo.findByLoanIdOpt(loanId);
        RestructuringLoanResponseDto restructuringLoanResponseDto = buildRestructureLoanResponse(existingLoan, token);
        additionalFacilityDetailsModel.ifPresent(restructuringLoanResponseDto::setAdditionalFacilityDetails);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, ""
                , "", LocalDateTime.now(), "Retrieve loan for restructure", "", "", "", existingLoan.getLoanAccount(),
                existingLoan.getPrincipal().toString(), existingLoan.getProductName(), existingLoan.getCustomerNumber(), existingLoan.getAcctNo(), httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), restructuringLoanResponseDto);

    }

    @Transactional(rollbackFor = Exception.class)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> reviewLoanRestructuring(LoanCheckerRequestDto request,
                                                                               boolean byASuperUser) {

        List<String> successfulJournalTransactionIds = new LinkedList<>();
        LoanModel loan = null;

        try {
            UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

            validateThatUserHasTheRightAuthority(userProfileDto, false);
            validateReviewRequest(request);
            LoanRestructuring loanRestructuring = null;

            if (byASuperUser) {
                loanRestructuring = loanRestructuringRepository
                        .findByLoanRequestId(request.getRequestId())
                        .orElseThrow(() -> new NotFoundException(String.format(
                                "There is no Pending restructure request for  request id: %s.", request.getRequestId())));
            } else {
                loanRestructuring = loanRestructuringRepository
                        .findByLoanRequestId(request.getRequestId())
                        .orElseThrow(() -> new NotFoundException(String.format(
                                "There is no Pending restructure request for  request id: %s.", request.getRequestId())));
            }

            LoanRequestModel loanRequestModel = loanRequestRepository
                    .findByRequestIdAndStatus(request.getRequestId(), LoanStatus.PENDING_APPROVAL)
                    .stream().findFirst()
                    .orElseThrow(
                            () -> new LoanRestructuringException("Loan cannot be restructured, No pending approval found", HttpStatus.BAD_REQUEST));

            LoanModel oldLoan = getDisbursedLoan(loanRestructuring.getOldLoanId());

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(oldLoan, true);

            if (loanOutstandingBalanceDto == null
                    || loanOutstandingBalanceDto.getLoanRepaymentSchedule() == null
                    || loanOutstandingBalanceDto.getLoanRepaymentSchedule().isEmpty()) {
                throw new LoanRestructuringException("Loan has no repayment schedule", HttpStatus.NOT_ACCEPTABLE);
            }

            AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

            log.info("Loan maturity date: {}", loanOutstandingBalanceDto.getLastDueDate());
            loanRequestModel.setLoanRequestType(LoanRequestType.RESTRUCTURING);
            LoanResponseBodyDto loanResponse = setupRequestAndReviewRequest(loanRequestModel, request,
                    auditMetaInfoDto);
            validateReviewedLoanResponse(loanResponse);

            Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection = loanRepaymentScheduleRepository
                    .findByLoanId(loanResponse.getLoan().getLoanId());
            LocalDate dueDate = getLongestDueDateForLoanId(repaymentScheduleModelCollection, loanResponse.getLoan().getLoanId());

            if (dueDate == null) {
                throw new LoanRestructuringException("Unable to determine loan maturity date for the restructured loan",
                        HttpStatus.INTERNAL_SERVER_ERROR);
            }

            log.info("Loan maturity local date: {}", dueDate);

            loan = loanRepository.findByLoanId(loanResponse.getLoan().getLoanId())
                    .orElseThrow(() -> new LoanRestructuringException(
                            "Reviewed loan record could not be found",
                            HttpStatus.INTERNAL_SERVER_ERROR));
            loan.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));

            log.info("Loan maturity local date time: {}", Timestamp.valueOf(dueDate.atStartOfDay()));

            loan = loanRepository.save(loan);
            loanResponse.setLoanMaturityDate(loan.getLoanMaturityDate());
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

            if (LoanActivityState.APPROVED.equals(request.getApprovalStatus())) {

                if (loanRestructuring.getGenerateAccount() != null && !loanRestructuring.getGenerateAccount()) {
                    processRestructuringFeePayments(loanRestructuring, loan, loanRequestModel, successfulJournalTransactionIds);
                    processLoanAccountPayments(loanRestructuring, loan, loanRequestModel, loanResponse.getLoanAccount(),
                            request, auditMetaInfoDto, successfulJournalTransactionIds);
                    loan.setApplicationStage(LoanActivityState.INITIATED);
                    loan.setStatus(LoanStatus.DISBURSED);
                    loan.setIsLoanRecord(true);
                    loanRepository.save(loan);
                } else {
                    processRestructuringFeePayments(loanRestructuring, oldLoan, loanRequestModel, successfulJournalTransactionIds);
                    processLoanAccountPayments(loanRestructuring, oldLoan, loanRequestModel, loanResponse.getLoanAccount(),
                            request, auditMetaInfoDto, successfulJournalTransactionIds);
                    commonUtil.closePaidOffLoans(oldLoan.getLoanId(), oldLoan.getLoanAccount());
                    oldLoan.setStatus(LoanStatus.CLOSED_RESCHEDULED);
                    oldLoan.setApplicationStage(LoanActivityState.CLOSED);
                    LoanModel loanModel = loanRepository.findByLoanId(loanResponse.getLoanId())
                            .orElseThrow(() -> new LoanRestructuringException(
                                    "Reviewed loan record could not be found",
                                    HttpStatus.INTERNAL_SERVER_ERROR));
                    if (loanModel.getDisburseAmount() != null && loanModel.getDisburseAmount().compareTo(BigDecimal.ZERO) >= 0) {
                        loanModel.setDisburseAmount(oldLoan.getDisburseAmount().add(loanModel.getDisburseAmount()));
                    } else {
                        loanModel.setDisburseAmount(oldLoan.getDisburseAmount());
                    }
                    loan.setDisburseDate(new Timestamp(System.currentTimeMillis()));
                    loanModel.setInterestValueScheduledDate(new Timestamp(System.currentTimeMillis()));
                    loan.setIsLoanRecord(true);
                    loanRepository.save(loanModel);
                }

                loanRestructuring.setStatus(RestructuringStatus.APPROVED);
                loanRestructuring.setLoanId(loanResponse.getLoanId());
                persistLoanRepaymentSchedule(loanOutstandingBalanceDto, loanRestructuring);

                loanActivityState = "APPROVED LOAN RESTRUCTURING";
                loanActivityComment = "Approved loan restructuring by ";
                loanActivityNextAction = "CLOSED_PAID_OFF";

                emailNotificationService.sendEmailNotificationUponLoanRestructuring(loanRestructuring, oldLoan, loanResponse.getLoanId());
            }
            loanRestructuringRepository.save(loanRestructuring);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                    "", "",
                    LocalDateTime.now(), "Review Loan restructuring", changedFields.toString(), auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loanResponse.getLoanAccount(), loanResponse.getLoan().getPrincipal().toString(),
                    loanResponse.getProductName(), oldLoan.getCustomerNumber(), loanRestructuring.getAcctNo(), httpServletRequest);

            commonUtil.logLoanActivities(loanResponse.getLoanId(), loanActivityState, loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction, loanActivityRepository);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

        } catch (NotFoundException | LoanRestructuringException e) {
            log.error("An error occurred while reviewing loan restructuring: {}", e.getMessage(), e);
            reverseJournal(successfulJournalTransactionIds);
            throw e; // Re-throw to ensure transaction rollback
        } catch (Exception e) {
            log.error("An unexpected error occurred while reviewing loan restructuring: {}", e.getMessage(), e);
            reverseJournal(successfulJournalTransactionIds);
            throw new LoanRestructuringException("An unexpected error occurred while reviewing the loan restructuring request - " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR, e);
        }
    }

    private LocalDate getLongestDueDateForLoanId(Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection, UUID loanId) {
        Optional<LoanRepaymentScheduleModel> result = repaymentScheduleModelCollection.stream()
                .filter(repaymentSchedule -> repaymentSchedule.getLoanId().equals(loanId))
                .max(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate));

        return result.map(LoanRepaymentScheduleModel::getDueDate).orElse(null);
    }

    @Transactional(rollbackFor = Exception.class)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanRestructureReview(UUID loanRequestId) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        if (Boolean.TRUE.equals(userProfile.getIs_superuser())) {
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

        if (userProfile != null && userProfile.getBranch_code() != null && !userProfile.getBranch_code().isEmpty()) {
            branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        if (userProfile == null) {
            throw new LoanRestructuringException("Current user profile is unavailable", HttpStatus.UNAUTHORIZED);
        }
        loanRequestModel.setReviewedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setReviewedById(userProfile.getId());
        loanRequestModel.setReviewedDate(getCurrentTimestamp());
        loanRequestModel.setReviewer(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setReviewerBranch(branchCode);
        String reviewerFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());


        loanRequestModel.setLastModifiedBy(reviewerFullName);
        loanRequestModel.setLastModifiedById(userProfile.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());


        if (LoanActivityState.IN_ISSUE.equals(request.getApprovalStatus())) {
            loanRequestModel.setApplicationStage(LoanActivityState.IN_ISSUE);
            loanRequestModel.setStatus(LoanStatus.CLOSED_REJECTED);
            loanRequestModel
                    .setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            loanRequestModel.setLastModifiedById(userProfile.getId());
            loanRequestModel.setLastModifiedDate(getCurrentTimestamp());

            LoanRequestModel updatedLoanRequest = loanRequestRepository.save(loanRequestModel);
            return commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);
        }

        if (isACorporateLoan(loanRequestModel.getLoanTypeName())) {
            return corporateLoanService.initiateDisbursementAndApproval(loanRequestModel, request,
                    propConfigs, auditMetaInfoDto);
        } else {
            return loanService.initiateDisbursementAndApproval(loanRequestModel, request,
                    auditMetaInfoDto);
        }
    }

    private void persistLoanRepaymentSchedule(LoanOutstandingBalanceDto loanOutstandingBalanceDto, LoanRestructuring loanRestructuring) {
        List<OutstandingBalPaidPerScheduleDto> balPaidPerScheduleDtoList =
                loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList() == null
                        ? Collections.emptyList()
                        : loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList();

        for (LoanRepaymentScheduleModel model : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            for (OutstandingBalPaidPerScheduleDto obpps : balPaidPerScheduleDtoList) {
                if (model.getId().equals(obpps.getScheduleId())) {
                    model.setTotalAmountPaid(obpps.getTotalAmountPaid());
                    BigDecimal currentInterestPaid = model.getInterestPaid() != null ? model.getInterestPaid() : BigDecimal.ZERO;
                    BigDecimal obppsInterestPaid = obpps.getInterestPaid() != null ? obpps.getInterestPaid() : BigDecimal.ZERO;
                    model.setInterestPaid(currentInterestPaid.add(obppsInterestPaid));

                    BigDecimal currentPrincipalPaid = model.getPrincipalPaid() != null ? model.getPrincipalPaid() : BigDecimal.ZERO;
                    BigDecimal obppstPrincipalPaid = obpps.getPrincipalPaid() != null ? obpps.getPrincipalPaid() : BigDecimal.ZERO;

                    model.setPrincipalPaid(currentPrincipalPaid.add(obppstPrincipalPaid));
                    model.setLoanStatus(LoanRepaymentStatus.RESCHEDULED);
                    if(model.getPaymentStatus() != null && model.getPaymentStatus().equals(LoanRepaymentStatus.PAID)) {
                        model.setPaymentStatus(LoanRepaymentStatus.PAID);
                    }
                    BigDecimal currentPenaltyPaid = model.getPenaltyPaid() != null ? model.getPenaltyPaid() : BigDecimal.ZERO;
                    BigDecimal obppsPenaltyPaid = obpps.getPenaltyPaid() != null ? obpps.getPenaltyPaid() : BigDecimal.ZERO;
                    model.setPenaltyPaid(currentPenaltyPaid.add(obppsPenaltyPaid));
                    model.setTotalAmount(model.getPrincipalPaid().add(model.getInterestPaid()).add(model.getPenaltyPaid()));
                    break;
                }
                if (!loanRestructuring.getGenerateAccount()) {
                    BigDecimal currentInterestPaid2 = model.getInterestPaid() != null ? model.getInterestPaid() : BigDecimal.ZERO;
                    BigDecimal obppsInterestPaid2 = obpps.getInterestPaid() != null ? obpps.getInterestPaid() : BigDecimal.ZERO;
                    model.setInterestPaid(currentInterestPaid2.add(obppsInterestPaid2));
                    model.setLoanStatus(LoanRepaymentStatus.RESCHEDULED);
                    if(model.getPaymentStatus() != null && model.getPaymentStatus().equals(LoanRepaymentStatus.PAID)) {
                        model.setPaymentStatus(LoanRepaymentStatus.PAID);
                    }
                    model.setInterestAccrued(BigDecimal.ZERO);
                    model.setPenalty(BigDecimal.ZERO);
                    model.setDeleted(true);
                    model.setDeleteBy(loanRestructuring.getReviewedBy());
                    model.setDeletedById(loanRestructuring.getReviewedById());
                    BigDecimal currentPrincipalPaid1 = model.getPrincipalPaid() != null ? model.getPrincipalPaid() : BigDecimal.ZERO;
                    BigDecimal obppstPrincipalPaid1 = obpps.getPrincipalPaid() != null ? obpps.getPrincipalPaid() : BigDecimal.ZERO;

                    model.setPrincipalPaid(currentPrincipalPaid1.add(obppstPrincipalPaid1));

                    model.setDeletedDate(LocalDateTime.now());
                    BigDecimal currentPenaltyPaid2 = model.getPenaltyPaid() != null ? model.getPenaltyPaid() : BigDecimal.ZERO;
                    BigDecimal obppsPenaltyPaid2 = obpps.getPenaltyPaid() != null ? obpps.getPenaltyPaid() : BigDecimal.ZERO;
                    model.setPenaltyPaid(currentPenaltyPaid2.add(obppsPenaltyPaid2));
                    model.setTotalAmount(model.getPrincipalPaid().add(model.getInterestPaid()).add(model.getPenaltyPaid()));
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
        LoanModel loan = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new LoanRestructuringException(
                        "Loan with loan id: " + loanId + " does not exist",
                        HttpStatus.BAD_REQUEST));

        if (!Arrays.asList(LoanStatus.DISBURSED, LoanStatus.EXPIRED).contains(loan.getStatus())) {
            throw new LoanRestructuringException(
                    "Loan is neither disbursed nor expired and cannot be liquidated. Current loan status: " + loan.getStatus(),
                    HttpStatus.BAD_REQUEST);
        }

        return loan;
    }

    private void validateOutstandingBalance(BigDecimal receivedOutstandingBal, BigDecimal systemCalcOutstandingBal) {

        if (receivedOutstandingBal.compareTo(systemCalcOutstandingBal) != 0) {
            throw new LoanRestructuringException("Incorrect outstanding balance. " +
                    "Kindly check the outstanding balance entered", HttpStatus.NOT_ACCEPTABLE);
        }
    }

    private void reverseJournal(List<String> successfulJournalTransactionIds) {
        log.info("Reversing loan restructuring transactions ");
        int index = 0;
        if (successfulJournalTransactionIds != null && !successfulJournalTransactionIds.isEmpty()) {
            while (index < successfulJournalTransactionIds.size()) {
                loanDisbursementService.journalReversal(successfulJournalTransactionIds.get(index));
                index++;
            }
        }
        log.info("Successfully Reversed loan restructuring transactions ");
    }

    private void validateReviewRequest(LoanCheckerRequestDto request) {
        if (request == null) {
            throw new LoanRestructuringException("Loan review request cannot be null", HttpStatus.BAD_REQUEST);
        }

        if (request.getRequestId() == null) {
            throw new LoanRestructuringException("Loan request id cannot be null", HttpStatus.BAD_REQUEST);
        }

        if (request.getApprovalStatus() == null) {
            throw new LoanRestructuringException("Approval status cannot be null", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateReviewedLoanResponse(LoanResponseBodyDto loanResponse) {
        if (loanResponse == null || loanResponse.getLoan() == null || loanResponse.getLoan().getLoanId() == null) {
            throw new LoanRestructuringException("Reviewed loan response is incomplete", HttpStatus.INTERNAL_SERVER_ERROR);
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
        LocalDate businessDate = CommonUtil.businessDate(camsService);
        LocalDate repaymentStartDate = request.getRepaymentStartDate();
        if (repaymentStartDate != null && repaymentStartDate.isBefore(businessDate)) {
            LocalDate adjustedDate = repaymentStartDate.withYear(businessDate.getYear())
                    .withMonth(businessDate.getMonthValue());
            loanDto.setRepaymentStartDate(adjustedDate);
            loanDto.setCustomStartDate(Timestamp.valueOf(repaymentStartDate.atStartOfDay()));
        } else {
            loanDto.setRepaymentStartDate(repaymentStartDate);
            loanDto.setCustomStartDate(request.getCustomStartDate());
        }

        loanDto.setCustomTenor(request.getCustomTenor());
        loanDto.setCustomTenorDuration(request.getCustomTenorDuration());
        loanDto.setBulletType(request.getBulletType());
        loanDto.setGenerateAccount(request.getGenerateAccount());
        loanDto.setLoanRequestType(LoanRequestType.RESTRUCTURING);
        loanDto.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
        loanDto.setIsSlab(request.getIsSlab());
        loanDto.setRepaymentDateRange(request.getRepaymentDateRange());
        // Difference between total outstanding balance and the new principal value
        BigDecimal difference = request.getNewPrincipal().subtract(request.getOutstandingBalance());
//        if (difference.compareTo(BigDecimal.ZERO) < 0) {
//            throw new LoanRestructuringException("new principal cannot be less than total outstanding balance",
//                    HttpStatus.BAD_REQUEST);when
//        } else
        if (difference.compareTo(BigDecimal.ZERO) <= 0) {
            loanDto.setInitiateDisbursement(false);
        } else if (difference.compareTo(BigDecimal.ZERO) > 0) {
            loanDto.setDisburseAmount(roundBigDecimalAmount(difference));

        }

        // Ensure repayment start date is not in the past - use business date if it is
        // LocalDate repaymentStartDate = request.getRepaymentStartDate();
        // if (repaymentStartDate != null && repaymentStartDate.isBefore(businessDate)) {
        //     loanDto.setRepaymentStartDate(businessDate);
        // } else {
        //     loanDto.setRepaymentStartDate(repaymentStartDate);
        // }

        requestWrapper.setLoan(loanDto);
        List<LoanAssetModel> loanAssetModels = loanAssetRepository.findAllByLoanIdAndIsRequestFalse(request.getLoanId());
        requestWrapper.setCollaterals(loanAssetModels);
        requestWrapper.setCharges(request.getCharges());
        return requestWrapper;
    }

    public RestructuringLoanResponseDto buildRestructureLoanResponse(LoanModel existingLoan, String token) {
        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(existingLoan, true);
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

        if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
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
        loanRestructuring.setRepaymentFrequency(request.getRepaymentFrequency());

        loanRestructuring
                .setCreatedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        loanRestructuring.setCreatedById(userProfileDto.getId());
        loanRestructuring.setTotalInterestAccrued(BigDecimal.ZERO);
        loanRestructuring.setTotalPenaltyAccrued(BigDecimal.ZERO);
        loanRestructuring.setTotalPrincipalOwed(request.getNewPrincipal());
        loanRestructuring.setTotalOutstandingBalance(request.getOutstandingBalance());
        loanRestructuring.setTotalInterestAccrued(loanOutstandingBalanceDto.getTotalInterestAccrued());
        loanRestructuring.setTotalPenaltyAccrued(loanOutstandingBalanceDto.getTotalOutstandingPenalty());
        loanRestructuring.setTotalPrincipalOwed(loanOutstandingBalanceDto.getTotalPrincipalOwed());
        loanRestructuring.setGenerateAccount(request.getGenerateAccount());
        return loanRestructuring;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    private void processLoanAccountPayments(LoanRestructuring loanRestructuring, LoanModel oldLoan, LoanRequestModel newLoanRequest, String newLoanAccountNumber,
                                            LoanCheckerRequestDto request, AuditMetaInfoDto auditMetaInfoDto, List<String> successfulJournalTransactionIds) {

//        BigDecimal totalPenalty = loanRestructuring.getTotalPenaltyAccrued();
//        BigDecimal totalInterestAccrued = loanRestructuring.getTotalInterestAccrued();
//        BigDecimal principalOwed = loanRestructuring.getTotalPrincipalOwed();

        BigDecimal totalPenalty = BigDecimal.ZERO;
        BigDecimal totalInterestAccrued = BigDecimal.ZERO;
//        if(!loanRestructuring.getGenerateAccount()) {
        totalPenalty = CommonUtil.safeDecimal(loanRestructuring.getTotalPenaltyAccrued());
        totalInterestAccrued = CommonUtil.safeDecimal(loanRestructuring.getTotalInterestAccrued());
//        }
        BigDecimal principalOwed = loanRestructuring.getTotalPrincipalOwed();
        String extraErrorMessage;
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(oldLoan.getProductId());

        try {

            postPaymentJournal(loanRestructuring, totalPenalty, totalInterestAccrued, principalOwed, oldLoan, newLoanRequest, productResponseDto,
                    newLoanAccountNumber, auditMetaInfoDto, successfulJournalTransactionIds);

        } catch (Exception ex) {

            log.error("LoanRestructuringService | Error paying loan restructuring outstanding balance for loan ID ["
                    + oldLoan.getLoanId() + "]", ex);
            extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
            throw new LoanRestructuringException(
                    String.format("Oops! We encountered an error while paying loan restructuring outstanding balance for this loan ID - %s", extraErrorMessage),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

    }


    private void postPaymentJournal(LoanRestructuring loanRestructuring, BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed, LoanModel oldLoan, LoanRequestModel newLoanRequest, ProductResponseDto productResponseDto,
                                    String newLoanAccountNumber, AuditMetaInfoDto auditMetaInfoDto, List<String> successfulJournalTransactionIds) {

        try {
            TransactionJournalDto transactionJournalDto = null;
            if(loanRestructuring.getGenerateAccount()) {
                transactionJournalDto = buildCustomerJournalDtoAndGenerateNewAccount(totalPenalty, interestAccrued, principalOwed,
                        newLoanAccountNumber, oldLoan, newLoanRequest, auditMetaInfoDto, productResponseDto);
            }else {
                transactionJournalDto = buildCustomerJournalDto(loanRestructuring, totalPenalty, interestAccrued, principalOwed,
                        newLoanAccountNumber, oldLoan, newLoanRequest, auditMetaInfoDto, productResponseDto);
            }
            log.info("LoanRestructuringService | Processing loan restructuring outstanding payments for Approver branch [{}]",
                    oldLoan.getReviewerBranch());

            if(!transactionJournalDto.getCreditEntries().isEmpty() && !transactionJournalDto.getDebitEntries().isEmpty()) {
                journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
                if (journalResponseStatus != null && journalResponseStatus.is_posting_success()) {
                    successfulJournalTransactionIds.add(journalResponseStatus.getTransactionId());
                }
                log.info("LoanRestructuringService | processed loan restructuring journal posting successfully | {}", journalResponseStatus == null ? "" : journalResponseStatus.getJournal_response_body());
            }
        } catch (Exception e) {
            log.error("LoanRestructuringService | Error processing loan restructuring journal posting", e);
            throw e;
        }
    }


    private TransactionJournalDto buildCustomerJournalDtoAndGenerateNewAccount(BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed, String newLoanAccountNumber,
                                                          LoanModel oldLoan, LoanRequestModel newLoanRequest, AuditMetaInfoDto auditMetaInfoDto,
                                                          ProductResponseDto productResponseDto) {

        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        BigDecimal totalDebitAmount = BigDecimal.ZERO;


        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {

            totalDebitAmount = totalDebitAmount.add(totalPenalty);

            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntries(),
                    AccountEventEnum.PenaltyRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional.get();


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

        }

        if (interestAccrued.compareTo(BigDecimal.ZERO) > 0) {

            totalDebitAmount = totalDebitAmount.add(interestAccrued);
            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntries(),
                    AccountEventEnum.InterestRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional.get();

            //TODO: Verify from Bayo how this multiple credit thing works
            accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.InterestRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                            .creditAmount(roundBigDecimalAmount(interestAccrued))
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

//            repaidAmountsDto.setRepaidInterest(interestAccrued);
        }

        if (principalOwed.compareTo(BigDecimal.ZERO) > 0) {
            totalDebitAmount = totalDebitAmount.add(principalOwed);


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
                .valueDate(CommonUtil.businessDate(camsService).toString())
                .creditEntries(creditEntries)
                .debitEntries(List.of(debitEntry))
                .build();
    }



    private TransactionJournalDto buildCustomerJournalDto(LoanRestructuring loanRestructuring, BigDecimal totalPenalty, BigDecimal interestAccrued, BigDecimal principalOwed, String newLoanAccountNumber,
                                                          LoanModel oldLoan, LoanRequestModel newLoanRequest, AuditMetaInfoDto auditMetaInfoDto,
                                                          ProductResponseDto productResponseDto) {

        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        principalOwed = principalOwed.subtract(loanRestructuring.getOldPrincipal());

        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {

            totalDebitAmount = totalDebitAmount.add(totalPenalty);

            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntries(),
                    AccountEventEnum.PenaltyRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional.get();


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

        }

        if (interestAccrued.compareTo(BigDecimal.ZERO) > 0) {

            totalDebitAmount = totalDebitAmount.add(interestAccrued);
            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntries(),
                    AccountEventEnum.InterestRepayment);

            AccountingEntryDto accountingEntry = accountingEntryOptional.get();

            //TODO: Verify from Bayo how this multiple credit thing works
            accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Credit")) {
                    TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.InterestRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                            .creditAmount(roundBigDecimalAmount(interestAccrued))
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

//            repaidAmountsDto.setRepaidInterest(interestAccrued);
        }

        if (principalOwed.compareTo(BigDecimal.ZERO) > 0) {
            totalDebitAmount = totalDebitAmount.add(principalOwed);


            TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                    .creditAccountNumber(oldLoan.getLoanAccount())
                    .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s", AccountEventEnum.PrincipalRepayment, oldLoan.getProductName(), oldLoan.getLoanAccount()))
                    .creditAmount(roundBigDecimalAmount(totalDebitAmount))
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
                .valueDate(CommonUtil.businessDate(camsService).toString())
                .creditEntries(creditEntries)
                .debitEntries(List.of(debitEntry))
                .build();
    }


    private void processRestructuringFeePayments(LoanRestructuring loanRestructuring, LoanModel oldLoan, LoanRequestModel newLoanRequest, List<String> successfulJournalTransactionIds) {

        List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries = new ArrayList<>();
        Collection<ChargeAndTaxModel> chargeAndTaxModels = new HashSet<>();

        LoanDetailDto loanDetailDto = LoanDetailDto.builder()
                .createdById(loanRestructuring.getCreatedById())
                .createdBy(loanRestructuring.getCreatedBy())
                .primaryAccount(oldLoan.getRepaymentAcct())
                //loan Request id goes in here
                .id(newLoanRequest.getRequestId())
                .isRequest(true)
                .loanAccount(oldLoan.getLoanAccount())
                .build();


        applyUpfrontChargeDeductionsOnRestructuredLoan(loanDetailDto, newLoanRequest.getPrincipal(), chargeAndTaxCreditEntries,
                chargeAndTaxDebitEntries, chargeAndTaxModels);

        BigDecimal totalChargeToDeductFromCustomer = BigDecimal.ZERO;

        for (TransactionJournalDto.DebitEntries debitEntries : chargeAndTaxDebitEntries) {
            totalChargeToDeductFromCustomer = totalChargeToDeductFromCustomer.add(debitEntries.getDebitAmount());
        }
        log.info(String.format("######### For restructuring fee, we are charging customer with " +
                "loanAccount %s this amount %s", oldLoan.getLoanAccount(), totalChargeToDeductFromCustomer));
        //Check if customer has this fee in his account
        if (totalChargeToDeductFromCustomer.compareTo(BigDecimal.ZERO) > 0) {
            validateThatCustomerCanPayFee(oldLoan, totalChargeToDeductFromCustomer);
        }

        if (!chargeAndTaxCreditEntries.isEmpty() && !chargeAndTaxDebitEntries.isEmpty()) {
            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(newLoanRequest.getCreatedBy())
                    .approvedBy(loanRestructuring.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(newLoanRequest.getInitiatorBranch())
                    .approvedByBranchCode(newLoanRequest.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .initiatedDate(getUTCDateTimeStamp())
                    .currencyCode(newLoanRequest.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .valueDate(CommonUtil.businessDate(camsService).toString())
                    .loanContractId(oldLoan.getLoanAccount())
                    .isFuture(false)
                    .isCrossCurrency(false)
                    .creditEntries(chargeAndTaxCreditEntries)
                    .debitEntries(chargeAndTaxDebitEntries)
                    .build();

            JournalResponseStatus journalStatusResponse = loanDisbursementService.postJournalEntry(transactionJournalDto);
            if (journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
                successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
            }
        }

    }


    private void validateThatCustomerCanPayFee(LoanModel loan, BigDecimal restructuringFee) {

        AccountRetrieverResponseDto accountDetails = commonUtil.fetchAccountDetails(loan.getRepaymentAcct());

        if (accountDetails == null) {
            throw new AccountOperationException("Unable to fetch account balance",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }

        if (accountDetails.getValue() == null || accountDetails.getValue().getAvailableBalance() == null) {
            throw new AccountOperationException(accountDetails.getErrorMessage(),
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }

        BigDecimal availableBalance = accountDetails.getValue().getAvailableBalance();
        BigDecimal minBalance = accountDetails.getValue().getMinBalance().compareTo(BigDecimal.ZERO) < 0
                ? BigDecimal.ZERO : accountDetails.getValue().getMinBalance();


        if (availableBalance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new LoanLiquidationException("Insufficient funds to cover transaction fees", HttpStatus.BAD_REQUEST);
        }

        availableBalance = availableBalance.subtract(minBalance);

        if (availableBalance.compareTo(restructuringFee) < 0) {
            throw new LoanLiquidationException("Customer has insufficient balance to pay restructuring fee. " +
                    "Kindly advise the customer to fund their account", HttpStatus.BAD_REQUEST);
        }
    }


    public void applyUpfrontChargeDeductionsOnRestructuredLoan(final LoanDetailDto loanDetailDto,
                                                               BigDecimal approvedPrincipleAmount, List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
                                                               List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries, Collection<ChargeAndTaxModel> chargeAndTaxModels) {

        List<ChargeResponseDto> listOfChargesAndTaxes;

        try {

            listOfChargesAndTaxes = chargeService.getAllChargesByLoanIdOrRequestId(loanDetailDto.getId());

            if (listOfChargesAndTaxes != null && !listOfChargesAndTaxes.isEmpty()) {
                log.info("LoanRestructuringService | applyUpfrontChargeDeductionsOnRestructuredLoan | chargeAndTaxResponseDto | object: {}", mapper.writeValueAsString(listOfChargesAndTaxes));
                listOfChargesAndTaxes.stream()
                        .filter((charge) -> charge.getAccountingEventType().equals(AccountEventEnum.Restructuring) && charge.getCharge_value() != null)
                        .forEach((charge) -> {

                            BigDecimal totalPayableCharge = loanDisbursementService.calculateTotalPayableChargesOnLoan(charge.getCharge_value(), approvedPrincipleAmount);

                            // If charge is > 0 then create a journal for the charge
                            if (totalPayableCharge.compareTo(BigDecimal.ZERO) > 0) {
                                ImpactedLedgerDto ledger = extractAccountLedger(charge.getImpactedLedgers());
                                if (ledger != null && ledger.getLedgerCode() != null) {
                                    String revenueLedger = ledger.getLedgerCode();
                                    TransactionJournalDto.CreditEntries chargeCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                            .creditAmount(roundBigDecimalAmount(totalPayableCharge))
                                            .creditNarration(String.format("Restructuring fee - %s - Loan Ref: %s ", charge.getName(), loanDetailDto.getLoanAccount()))
                                            .creditAccountNumber(revenueLedger)
                                            .build();

                                    // create debit entry - that will later be posted to the journal
                                    TransactionJournalDto.DebitEntries chargeDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                            .debitAmount(roundBigDecimalAmount(totalPayableCharge))
                                            .debitNarration(String.format("Restructuring fee - %s deduction for Loan Ref: %s ", charge.getName(), loanDetailDto.getLoanAccount()))
                                            .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                            .build();

                                    chargeAndTaxCreditEntries.add(chargeCreditEntry);
                                    chargeAndTaxDebitEntries.add(chargeDebitEntry);

                                    // create a chargeAndTax object representing the transaction that will later be logged into the database
                                    ChargeAndTaxModel chargeModel = loanDisbursementService.createChargeObjectAppendToCollections(loanDetailDto, null, charge, totalPayableCharge);
                                    chargeAndTaxModels.add(chargeModel);

                                    // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                    if (charge.getChargeApplicableTaxArray() != null) {
                                        charge.getChargeApplicableTaxArray().stream()
                                                .forEach((applicableTax) -> {
                                                    String accessToken = CommonUtil.getCurrentUserToken();

                                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTaxId().toString(), CommonUtil.prependBearerToAccessToken(accessToken));
                                                    if (taxResponseBodyDto != null) {
                                                        BigDecimal totalPayableTax = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);

                                                        Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> taxLedger = CommonUtil
                                                                .getTaxLedgerCode(taxResponseBodyDto.getData().getTax_impacted_ledgers());

                                                        if (taxLedger.isPresent() && totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
                                                            TransactionJournalDto.CreditEntries taxCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                                                    .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                                                    .creditNarration(String.format("Restructuring fee - %s applicable to - Loan Ref: %s ", applicableTax.getTaxName(), loanDetailDto.getLoanAccount()))
                                                                    .creditAccountNumber(taxLedger.get().getLedger_code())
                                                                    .build();

                                                            TransactionJournalDto.DebitEntries taxDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                                                    .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                                                    .debitNarration(String.format("Restructuring fee - %s applicable to  - Loan Ref: %s ", applicableTax.getTaxName(), loanDetailDto.getLoanAccount()))
                                                                    .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                                                    .build();

                                                            chargeAndTaxCreditEntries.add(taxCreditEntry);
                                                            chargeAndTaxDebitEntries.add(taxDebitEntry);

                                                            // create a tax object representing the transaction that will later be logged into the database
                                                            ChargeAndTaxModel taxModel = loanDisbursementService.createTaxObjectAppendToCollections(loanDetailDto, null, taxResponseBodyDto, totalPayableTax);
                                                            chargeAndTaxModels.add(taxModel);
                                                        }
                                                    }
                                                });
                                    }
                                }
                            }
                        });
            }
        } catch (Exception exception) {
            log.error("LoanRestructuringService | applyUpfrontChargeDeductionsOnRestructuredLoan | Exception occurred calculating loan Restructuring charges {}", exception.getLocalizedMessage());
        }
    }

}
