package co.peerless.seabaas.services;

import co.elastic.clients.elasticsearch.security.UserProfile;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanInterestRateDto;
import co.peerless.seabaas.dto.request.BulkRequestReviewDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.*;
import co.peerless.seabaas.enums.*;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.exceptions.LoanLiquidationException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.*;
import co.peerless.seabaas.repository.lms.*;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.ExcelProcessingUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.print.Pageable;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static co.peerless.seabaas.enums.LoanTenorPeriod.*;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;

@Service
@Slf4j
@RequiredArgsConstructor
public class LoanUpdateService {
    private final LoanRepository loanRepository;
    private final ProductRepository productRepository;
    private final ModelMapper modelMapper;
    private final CommonUtil commonUtil;
    private final SystemsAuditUtil systemsAuditUtil;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final AuditLogPublisherService auditLogPublisherService;
    private final LoanInterestUploadRepository loanInterestUploadRepository;
    private final LoanInterestBatchSummaryRepository loanInterestBatchSummaryRepository;
    private final CamsService camsService;

    public static final String INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY = "INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY";
    public static final String INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY = "INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY";


    //Single loan interest update
    @Transactional
    public ResponseBodyWrapperDto<String> updateSingleInterestRate(LoanInterestRateDto loanInterestRateDto) {
        log.info("Starting interest rate update for loan account: {} - inside updateSingleInterestRate method", loanInterestRateDto.getLoanAccount());
        LoanModel loan = null;
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        try {
            validateThatUserHasTheRightAuthority(userProfileDto, true);
            loan = fetchLoan(loanInterestRateDto.getLoanAccount());

            BigDecimal oldInterestRate = loan.getInterestRate();
            BigDecimal newInterestRate = loanInterestRateDto.getInterestRate();
            log.info("Changing interest rate from {} to {}", oldInterestRate, newInterestRate);

            LoanRequestModel loanRequestModel = buildAndPersistLoanRequestModel(loan, userProfileDto, LoanRequestType.INTEREST_RATE_MODIFICATION,
                    newInterestRate);
            // Validate new interest rate against product max limit
            validateMaxProductInterestLimitForSingleLoan(loan, newInterestRate);

            if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setRequestId(loanRequestModel.getRequestId());
                return automaticallyApproveInterestRate(requestReviewDto);
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Request interest rate modification from " + oldInterestRate + "to " + newInterestRate, "", "", "", loan.getLoanId().toString(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), "INTEREST RATE MODIFICATION REQUEST",
                    "Interest rate modification request initiated by " + userProfileDto.getFirstname(), userProfileDto,
                    "REVIEW", loanActivityRepository);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Interest rate change request created Successfully");

        } catch (Exception ex) {
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Request interest rate modification", "", "", "",
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanReRepaymentScheduleService | updateSingleInterestRate : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }
            throw ex;
        }
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    private void validateThatUserHasTheRightAuthority(UserProfileDto userProfileDto, boolean isARequest) {
        log.info("validateThatUserHasTheRightAuthority | reviewSingleInterestRate | User permissions", userProfileDto.getPermissions());

        if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
            return;
        }

        log.info("validateThatUserHasTheRightAuthority | reviewSingleInterestRate | User permissions", userProfileDto.getPermissions());

        if (isARequest) {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        } else {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY)) {
                    return;
                }
            }
        }

        throw new LoanLiquidationException("Access denied: insufficient permissions for this operation",
                HttpStatus.FORBIDDEN);
    }

    private LoanRequestModel buildAndPersistLoanRequestModel(LoanModel loanModel, UserProfileDto userProfileDto,
                                                             LoanRequestType loanRequestType, BigDecimal newInterestRate) {

        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LoanRequestModel loanRequestModel = modelMapper.map(loanModel, LoanRequestModel.class);
        loanRequestModel.setRequestId(null); //creates a new entry
        loanRequestModel.setLoanRequestType(loanRequestType);
        loanRequestModel.setCreatedBy(creatorFullName);
        loanRequestModel.setCreatedById(userProfileDto.getId());
        loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
        loanRequestModel.setIsLoanRequest(true);
        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
        loanRequestModel.setLastModifiedBy(creatorFullName);
        loanRequestModel.setLastModifiedById(userProfileDto.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        loanRequestModel.setType(InterestManagementType.INTEREST.name());
        //override the interest rate.with the new one
        loanRequestModel.setInterestRate(newInterestRate);
        return loanRequestRepository.save(loanRequestModel);
    }


    @Transactional
    public ResponseBodyWrapperDto<String> reviewSingleInterestRate(RequestReviewDto requestReviewDto) {
        log.info("Starting interest rate update review for loan request id: {} - inside reviewSingleInterestRate method",
                requestReviewDto.getRequestId());
        LoanModel loan = null;
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        LoanRequestModel request;

        try {
            String responseMessage = "";
            validateThatUserHasTheRightAuthority(userProfileDto, false);
            String loanActivityState = "";
            String loanActivityComment = "";
            String loanActivityNextAction = "";
            request = getTheLoanRequest(requestReviewDto);

            if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.REJECTED)) {

                log.info("Starting Rejection of interest rate update review for loan account: {} - " +
                        "inside reviewSingleInterestRate method | rejecting interest rate change", request.getLoanAccount());

                updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.CLOSED_REJECTED,
                        LoanActivityState.IN_ISSUE, userProfileDto);
                responseMessage = "Interest Rate Change Request Rejected.";
                loanActivityState = "REJECTED INTEREST RATE CHANGE REQUEST";
                loanActivityComment = "Rejected interest rate change by ";
                loanActivityNextAction = "REJECTED";

            } else if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.APPROVED)) {
                log.info("Starting Approval  of interest rate update review for loan account: {} - " +
                        "inside reviewSingleInterestRate method | Approving interest rate change", request.getLoanAccount());

                loan = loanRepository.findByLoanAccountNumber(request.getLoanAccount());

                if (loan != null) {
                    updateLoanInterestRate(loan, request.getInterestRate());
                } else {
                    throw new BadRequestException("loan not found for this request id");
                }

                log.info("inside updateSingleInterestRate method | Loan found for account: {}, Current Interest Rate: {}%",
                        loan.getLoanAccount(), request.getInterestRate());

//                processRepaymentSchedule(loan);
                log.info("Finished processRepaymentSchedule for loan account: {}", loan.getLoanAccount());

                updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.APPROVED,
                        LoanActivityState.APPROVED, userProfileDto);

                responseMessage = "Interest Rate Change Request approved.";
                loanActivityState = "APPROVED INTEREST RATE CHANGE";
                loanActivityComment = "Approved interest rate change by ";
                loanActivityNextAction = "APPROVED";

            }

            assert loan != null;
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Review full loan liquidation", "", auditMetaInfoDto.getDebitAccountLedgers(),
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
                        "Approved interest rate modification", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanRepaymentScheduleService | reviewSingleInterestRate : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw ex;
        }
    }

    private LoanRequestModel getTheLoanRequest(RequestReviewDto requestReviewDto) {
        return loanRequestRepository.findByRequestIdAndLoanRequestTypeAndStatus(requestReviewDto.getRequestId(),
                        LoanRequestType.INTEREST_RATE_MODIFICATION, LoanStatus.PENDING_APPROVAL)
                .orElseThrow(() -> new BadRequestException("There is no loan request pending for this loan"));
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
        loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
        loanRequestModel.setLastModifiedById(userProfileDto.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        loanRequestModel.setLastModifiedBy(reviewerFullName);
        loanRequestRepository.save(loanRequestModel);
    }

    private ResponseBodyWrapperDto<String> automaticallyApproveInterestRate(RequestReviewDto requestReviewDto) {
        return reviewSingleInterestRate(requestReviewDto);
    }


    public String validateBulkLoanInterestRates(MultipartFile file) throws IOException {
        log.info("Starting bulk interest rate file validation for file: {} - inside validateBulkLoanInterestRates method", file.getOriginalFilename());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        validateThatUserHasTheRightAuthority(userProfile, true);
        ExcelProcessingUtil.quickFileValidation(file);
        return UUID.randomUUID().toString();
    }

    @Transactional
    @Async
    public void processBulkLoanInterestRates(MultipartFile file, String batchId) throws IOException {
        log.info("Starting bulk interest rate update for batchId: {} - inside validateBulkLoanInterestRates method", batchId);
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        String creatorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        LoanModel loan = null;
        try {
            validateThatUserHasTheRightAuthority(userProfile, true);
            List<LoanInterestRateDtoV2> rows = ExcelProcessingUtil.convertCSVRows(file);

            int validCount = 0;
            int invalidCount = 0;

            List<LoanInterestUploadModel> entities = new ArrayList<>();

            for (LoanInterestRateDtoV2 dto : rows) {

                if (dto.isValid()) {
                    validCount++;
                } else {
                    invalidCount++;
                }

                loan = fetchLoan2(dto.getLoanAccount());

                if (loan == null) {
                    log.error("Loan account {} not found or not in DISBURSED status, skipping.", dto.getLoanAccount());
                    dto.setValid(false);
                    dto.setMessage("failed");
                    dto.setReason("Loan account not found or not in DISBURSED status");
                    persistRecord(dto, userProfile, batchId, creatorFullName);
                    continue;
                }

                // Validate interest rate limit and only proceed if valid
                if (!validateMaxProductInterestLimitForBulkLoan(loan, dto.getInterestRate())) {
                    log.warn("Skipping loan account {} due to interest rate validation failure.", loan.getLoanAccount());
                    dto.setValid(false);
                    dto.setMessage("failed");
                    dto.setReason("Skipping loan account due to interest rate validation failure");
                    persistRecord(dto, userProfile, batchId, creatorFullName);
                    continue;
                }

                // Moratorium
                LoanRateValidationResult validation =
                        validateInterestRateChange(loan, CommonUtil.businessDate(camsService));

                if (!validation.isValid()) {
                    log.warn("Skipping loan account {} due to Moratorium validation failure.", loan.getLoanAccount());
                    dto.setValid(false);
                    dto.setMessage(validation.getMessage());
                    dto.setReason(validation.getReason());
                    persistRecord(dto, userProfile, batchId, creatorFullName);
                    continue;
                }

                LoanRequestModel loanRequestModel = buildAndPersistLoanRequestModel(loan, userProfile, LoanRequestType.INTEREST_RATE_MODIFICATION,
                        dto.getInterestRate());

                if (Boolean.TRUE.equals(userProfile.getIs_superuser())) {
                    RequestReviewDto requestReviewDto = new RequestReviewDto();
                    requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                    requestReviewDto.setRequestId(loanRequestModel.getRequestId());
                    automaticallyApproveInterestRate(requestReviewDto);
                }

                processAndLogInterestRateUpdate(loan, dto);

                persistRecord(dto, userProfile, batchId, creatorFullName);

                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                        "Request interest rate modification from " + loan.getInterestRate() + "to " + dto.getInterestRate(), "", "", "", loan.getLoanId().toString(),
                        loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                        httpServletRequest);

                commonUtil.logLoanActivities(loan.getLoanId(), "INTEREST RATE MODIFICATION REQUEST",
                        "Interest rate modification request initiated by " + userProfile.getFirstname(), userProfile,
                        "REVIEW", loanActivityRepository);
            }

            LoanInterestBatchSummaryModel batch = new LoanInterestBatchSummaryModel();
            batch.setBatchId(batchId);
            batch.setTotalCount(rows.size());
            batch.setValidCount(validCount);
            batch.setInvalidCount(invalidCount);
            batch.setStatus("PROCESSING");
            batch.setCreatedById(userProfile.getId());
            batch.setCreatedBy(creatorFullName);
            batch.setDateCreated(getCurrentTimestamp());

            loanInterestBatchSummaryRepository.save(batch);

        } catch (Exception ex) {
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Request bulk interest rate modification", "", "", "",
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanUpdateService | validateBulkLoanInterestRates : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }
            log.error("EXCEPTION IN PROCESSING BULK: {}", ex.getMessage(), ex);
            throw ex;
        }
    }

    public LoanRateValidationResult validateInterestRateChange(
            LoanModel loan,
            LocalDate businessDate) {

        LoanRateValidationResult result = new LoanRateValidationResult();

        LocalDate interestRateChangeDate = LocalDate.now();

        // Rule 1: Interest rate change date must equal business date
        if (!interestRateChangeDate.equals(businessDate)) {

            result.setValid(false);
            result.setMessage("fail");
            result.setReason("Interest rate change date must equal business date");

            return result;
        }

        // Rule 2: Prevent backdating
        if (interestRateChangeDate.isBefore(businessDate)) {

            result.setValid(false);
            result.setMessage("fail");
            result.setReason("Back-dating interest rate change is not supported");

            return result;
        }

        LocalDate loanDisbursedDate = loan.getDisburseDate()
                .toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        // Rule 3: Interest rate change date must be after loan effective date
        if (!interestRateChangeDate.isAfter(loanDisbursedDate)) {

            result.setValid(false);
            result.setMessage("fail");
            result.setReason("Interest rate change date must be after loan effective date");

            return result;
        }

        // Rule 4: Check moratorium
        if (loan.getIsMoratoriumReq()) {
            if (loan.getMoratoriumValue() != null && loan.getMoratoriumValue() > 0) {

                LocalDate moratoriumEndDate = calculateMoratoriumEndDate(loan);

                if (!interestRateChangeDate.isAfter(moratoriumEndDate)) {

                    result.setValid(false);
                    result.setMessage("fail");
                    result.setReason("Loan is still within moratorium period until " + moratoriumEndDate);

                    return result;
                }
            }
        }

        LocalDate maturityDate = calculateLoanMaturityDate(loan);
        if (interestRateChangeDate.isAfter(maturityDate)) {

            result.setValid(false);
            result.setMessage("fail");
            result.setReason("Interest rate change date cannot be after loan maturity date");

            return result;
        }

        result.setValid(true);
        result.setMessage("pass");

        return result;
    }

    private LocalDate calculateLoanMaturityDate(LoanModel loan) {

        LocalDate startDate = loan.getDisburseDate()
                .toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        int tenor = loan.getTenorValue();

        LocalDate maturity = switch (loan.getTenorPeriod()) {
            case DAYS -> startDate.plusDays(tenor);
            case WEEKS -> startDate.plusWeeks(tenor);
            case MONTHS -> startDate.plusMonths(tenor);
            case YEARS -> startDate.plusYears(tenor);
            default -> throw new IllegalStateException("Unsupported tenor period");
        };

        if (loan.getMoratoriumDuration() == MoratoriumDuration.NOT_INCLUDED_IN_LOAN) {

            LocalDate moratoriumEnd = calculateMoratoriumEndDate(loan);

            long extraDays = ChronoUnit.DAYS.between(startDate, moratoriumEnd);

            maturity = maturity.plusDays(extraDays);
        }

        return maturity;
    }

    private LocalDate calculateMoratoriumEndDate(LoanModel loan) {

        LocalDate startDate = loan.getDisburseDate()
                .toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        int value = loan.getMoratoriumValue();

        return switch (loan.getMoratoriumPeriod()) {
            case "DAYS" -> startDate.plusDays(value);
            case "WEEKS" -> startDate.plusWeeks(value);
            case "MONTHS" -> startDate.plusMonths(value);
            case "YEARS" -> startDate.plusYears(value);
            default -> throw new IllegalStateException("Unsupported moratorium period");
        };
    }

    private void persistRecord(LoanInterestRateDtoV2 dto,
                               UserProfileDto userProfile,
                               String batchId,
                               String creatorFullName) {
        LoanInterestUploadModel entity = new LoanInterestUploadModel();

        entity.setBatchId(batchId);
        entity.setLoanAccount(dto.getLoanAccount());
        entity.setInterestRate(dto.getInterestRate());
        entity.setValid(dto.isValid());
        entity.setMessage(dto.getMessage());
        entity.setReason(dto.getReason());
        entity.setCreatedById(userProfile.getId());
        entity.setCreatedBy(creatorFullName);
        entity.setDateCreated(getCurrentTimestamp());
        entity.setProcessed(true);

        loanInterestUploadRepository.saveAndFlush(entity);
    }


    private List<LoanModel> fetchLoansByAccountNumbers(List<String> loanAccounts) {
        return loanRepository.findByLoanAccountInAndStatus(loanAccounts, LoanStatus.DISBURSED);
    }


    private void processAndLogInterestRateUpdate(LoanModel loan, LoanInterestRateDtoV2 row) {
        log.info("Processing interest rate update for loan account: {}", row.getLoanAccount());

        BigDecimal oldInterestRate = loan.getInterestRate();
        updateLoanInterestRate(loan, row.getInterestRate());
        log.info("Loan found for account: {}, Current Interest Rate: {}%, old interest rate {}%", loan.getLoanAccount(), loan.getInterestRate(), oldInterestRate);

//        processRepaymentSchedule(loan);
//        logInterestRateHistory(loan, oldInterestRate);
        log.info("Logged interest rate change for loan account: {}", loan.getLoanAccount());
    }

    private LoanModel fetchLoan(String loanAccount) {
        return loanRepository.findByLoanAccountAndStatus(loanAccount, LoanStatus.DISBURSED)
                .orElseThrow(() -> new NotFoundException("Loan account not found or not in DISBURSED status: " + loanAccount));
    }

    private LoanModel fetchLoan2(String loanAccount) {
        return loanRepository.findByLoanAccountAndStatus(loanAccount, LoanStatus.DISBURSED)
                .orElse(null);
    }

    private void updateLoanInterestRate(LoanModel loan, BigDecimal newInterestRate) {
        loan.setInterestRate(newInterestRate);
        loanRepository.save(loan);
        log.info("Updated interest rate for loan account: {} to {}%", loan.getLoanAccount(), newInterestRate);
    }


    private boolean validateMaxProductInterestLimitForBulkLoan(LoanModel loan, BigDecimal newInterestRate) {
        Optional<ProductModel> productOpt = getProductForLoan(loan);

        if (productOpt.isEmpty()) {
            log.warn("Product (ID: {}) is inactive or not found for loan account: {}", loan.getProductId(), loan.getLoanAccount());
            return false;
        }
        ProductModel product = productOpt.get();
        log.info("Product data retrieved with max interest rate of: {}", product.getMaxInterestRate());

        if (product.getMaxInterestRate() != null) {
            if (isInterestRateExceedingLimit(newInterestRate, product.getMaxInterestRate())) {
                log.warn("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(), newInterestRate, product.getMaxInterestRate());
                return false;
            }
        } else {
            if (isInterestRateExceedingLimit(newInterestRate, BigDecimal.ZERO)) {
                log.warn("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(), newInterestRate, BigDecimal.ZERO);
                return false;
            }
        }
        return true;
    }

    private boolean isInterestRateExceedingLimit(BigDecimal newRate, BigDecimal maxRate) {
        return newRate.compareTo(maxRate) > 0;
    }

    private Optional<ProductModel> getProductForLoan(LoanModel loan) {
        return productRepository.findByIdAndIsActive(loan.getProductId());
    }

    private void validateMaxProductInterestLimitForSingleLoan(LoanModel loan, BigDecimal newInterestRate) {
        Optional<ProductModel> productOpt = getProductForLoan(loan);

        if (productOpt.isEmpty()) {
            String errorMessage = String.format("Product (ID: %s) is inactive or not found for loan account: %s",
                    loan.getProductId(), loan.getLoanAccount());
            log.warn(errorMessage);
            throw new BadRequestException(errorMessage);
        }

        ProductModel product = productOpt.get();
        log.info("Product data retrieved with max interest rate of: {}%", product.getMaxInterestRate());

        if (product.getMaxInterestRate() != null) {
            if (isInterestRateExceedingLimit(newInterestRate, product.getMaxInterestRate())) {
                String errorMessage = String.format("Interest rate update failed for loan account: %s. New rate %.2f%% exceeds max allowed %.2f%% for product",
                        loan.getLoanAccount(), newInterestRate, product.getMaxInterestRate());
                log.warn(errorMessage);
                throw new BadRequestException(errorMessage);
            }
        } else {
            if (isInterestRateExceedingLimit(newInterestRate, BigDecimal.ZERO)) {
                String errorMessage = String.format("Interest rate update failed for loan account: %s. New rate %.2f%% exceeds max allowed %.2f%% for product",
                        loan.getLoanAccount(), newInterestRate, BigDecimal.ZERO);
                log.warn(errorMessage);
                throw new BadRequestException(errorMessage);
            }
        }
    }


    public ResponseBodyWrapperDto<Page<LoanInterestUploadModel>> getBatchRecords(String batchId,
                                                                                 int page, int size,
                                                                                 String sortBy, String sortOrder) {
        try {

            PageRequest pageRequest = PageRequest
                    .of(page, size, Sort.Direction.fromString(sortOrder), sortBy);

            Page<LoanInterestUploadModel> validRows =
                    loanInterestUploadRepository.findByBatchId(batchId, pageRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), validRows);
        } catch (Exception e) {
            log.error("Exception in getBatchRecords: ", e);
            throw e;
        }
    }

    public ResponseBodyWrapperDto<BatchStatusResponse> getBatchStatus(String batchId) {
        try {
            LoanInterestBatchSummaryModel batch =
                    loanInterestBatchSummaryRepository.findByBatchId(batchId)
                            .orElseThrow(() ->
                                    new RuntimeException("Batch not found"));

            BatchStatusResponse response = new BatchStatusResponse();

            response.setBatchId(batch.getBatchId());
            response.setTotalRecords(batch.getTotalCount());
            response.setValidRecords(batch.getValidCount());
            response.setInvalidRecords(batch.getInvalidCount());
//        response.setProcessedRecords(batch.getProcessedRecords());
            response.setStatus(batch.getStatus());

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);
        } catch (Exception e) {
            log.error("Exception in getBatchStatus: ", e);
            throw e;
        }
    }

    @Transactional
    public ResponseBodyWrapperDto<List<BulkRequestReviewResponse>> reviewBulkInterestRate(BulkRequestReviewDto bulkRequestReviewDto) {
        log.info("Starting Bulk interest rate update review for batch id: {} - inside reviewBulkInterestRate method",
                bulkRequestReviewDto.getBatchId());
        LoanModel loan = null;
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        LoanRequestModel request;

        try {
            List<BulkRequestReviewResponse> response = new ArrayList<>();
            String responseMessage = "";
            validateThatUserHasTheRightAuthority(userProfileDto, false);
            String loanActivityState = "";
            String loanActivityComment = "";
            String loanActivityNextAction = "";
            for (RequestReviewDto requestReviewDto : bulkRequestReviewDto.getReviews()) {
                request = getTheLoanRequest(requestReviewDto);
                BulkRequestReviewResponse bulkResponse = new BulkRequestReviewResponse();
                if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.REJECTED)) {

                    log.info("Starting Rejection of interest rate update review for loan account: {} - " +
                            "inside reviewBulkInterestRate method | rejecting interest rate change", request.getLoanAccount());

                    updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.CLOSED_REJECTED,
                            LoanActivityState.IN_ISSUE, userProfileDto);
                    responseMessage = "Interest Rate Change Request Rejected.";
                    loanActivityState = "REJECTED INTEREST RATE CHANGE REQUEST";
                    loanActivityComment = "Rejected interest rate change by ";
                    loanActivityNextAction = "REJECTED";
                    bulkResponse.setResponseMessage(responseMessage);
                    bulkResponse.setRequestId(requestReviewDto.getRequestId());

                } else if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.APPROVED)) {
                    log.info("Starting Approval  of interest rate update review for loan account: {} - " +
                            "inside reviewBulkInterestRate method | Approving interest rate change", request.getLoanAccount());

                    loan = loanRepository.findByLoanAccountNumber(request.getLoanAccount());

                    if (loan != null) {
                        updateLoanInterestRate(loan, request.getInterestRate());
                    } else {
                        throw new BadRequestException("loan not found for this request id");
                    }

                    log.info("inside reviewBulkInterestRate method | Loan found for account: {}, Current Interest Rate: {}%",
                            loan.getLoanAccount(), request.getInterestRate());

//                processRepaymentSchedule(loan);
//                    log.info("Finished processRepaymentSchedule for loan account: {}", loan.getLoanAccount());

                    updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.APPROVED,
                            LoanActivityState.APPROVED, userProfileDto);

                    responseMessage = "Interest Rate Change Request approved.";
                    loanActivityState = "APPROVED INTEREST RATE CHANGE";
                    loanActivityComment = "Approved interest rate change by ";
                    loanActivityNextAction = "APPROVED";
                    bulkResponse.setResponseMessage(responseMessage);
                    bulkResponse.setRequestId(requestReviewDto.getRequestId());
                }

                response.add(bulkResponse);

                assert loan != null;
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                        "Review interest rate change", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(), loan.getLoanAccount(),
                        loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                        httpServletRequest);

                commonUtil.logLoanActivities(loan.getLoanId(), loanActivityState,
                        loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction,
                        loanActivityRepository);

            }
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);

        } catch (Exception ex) {

            log.info(
                    "LoanUpdateService | reviewBulkInterestRate : Interest rate change review failed | error message : {}",
                    ex.getMessage(), ex);
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Approved interest rate modification", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanUpdateService | reviewBulkInterestRate : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw ex;
        }
    }

}
