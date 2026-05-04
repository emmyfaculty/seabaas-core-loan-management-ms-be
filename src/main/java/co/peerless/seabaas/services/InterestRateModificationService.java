package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanInterestRateDto;
import co.peerless.seabaas.dto.request.*;
import co.peerless.seabaas.dto.response.*;
import co.peerless.seabaas.enums.*;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.LoanLiquidationException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.*;
import co.peerless.seabaas.repository.lms.*;
import co.peerless.seabaas.repository.lms.specification.BulkInterestUpdateRequestSpecification;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.client.ml.inference.preprocessing.Multi;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;

@Service
@Slf4j
@RequiredArgsConstructor
public class InterestRateModificationService {
    private final LoanRepository loanRepository;
    private final ProductRepository productRepository;
    private final ModelMapper modelMapper;
    private final CommonUtil commonUtil;
    private final SystemsAuditUtil systemsAuditUtil;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final AuditLogPublisherService auditLogPublisherService;
    private final LoanInterestUploadRepository loanInterestUploadRepository;
    private final CamsService camsService;
    private final BulkLoanSummaryRepository bulkLoanSummaryRepository;
    private final AsyncInterestRateModificationService asyncLoanUpdateService;
    private final BulkLoanLiquidationService bulkLoanLiquidationService;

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

            loan = loanRepository.findByLoanAccountAndStatus(loanInterestRateDto.getLoanAccount(), LoanStatus.DISBURSED)
                    .orElseThrow(() ->
                            new NotFoundException("Loan account not found or not in DISBURSED status: " + loanInterestRateDto.getLoanAccount()));

            BigDecimal oldInterestRate = loan.getInterestRate();
            BigDecimal newInterestRate = loanInterestRateDto.getInterestRate();
            log.info("Changing interest rate from {} to {}", oldInterestRate, newInterestRate);

            validateInterestRateHasChanged(oldInterestRate, newInterestRate);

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
//            validateThatUserHasTheRightAuthority(userProfileDto, false);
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


    private void updateLoanInterestUpdateRequest(LoanInterestUploadModel loanInterestUploadModel,
                                                 String comment,
                                                 UserProfileDto userProfileDto) {

        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        loanInterestUploadModel.setRequestStatus(LoanStatus.PROCESSING);
        loanInterestUploadModel.setApplicationStage(LoanActivityState.PROCESSING);
        loanInterestUploadModel.setReviewer(reviewerFullName);
        loanInterestUploadModel.setReviewerComment(comment);
        loanInterestUploadModel.setReviewedById(userProfileDto.getId());
//        loanInterestUploadModel.setRequestStatus(RequestStatusEnum.ACTIVE);
        loanInterestUploadModel.setLastModifiedById(userProfileDto.getId());
        loanInterestUploadModel.setLastModifiedDate(getCurrentTimestamp());
        loanInterestUploadModel.setLastModifiedBy(reviewerFullName);
        loanInterestUploadModel.setProcessed(true);
//        loanInterestUploadRepository.save(loanInterestUploadModel);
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


    public BulkLoanSummaryModel persistBulkLoanSummary(List<LoanInterestRateDtoV2> rows,
                                                       String loanType, String batchId
            , String fileName
            , MultipartFile file
    ) {
        final String originalFilename = file.getOriginalFilename();
        final String renamedFilename = buildBulkInterestChangeUploadFilename(batchId, originalFilename);
        final MultipartFile dmsFile = new co.peerless.seabaas.util.RenamedMultipartFile(file, renamedFilename);

        DocumentUploadResponse uploadResponse = bulkLoanLiquidationService.uploadFileToDocumentService(dmsFile);
        String fileId = null;
        String fileUrl = null;
        String uploadFileName = null;
        if (uploadResponse != null && uploadResponse.getData() != null) {
            fileId = uploadResponse.getData().getId();
            fileUrl = uploadResponse.getData().getUrl();
            uploadFileName = uploadResponse.getData().getFileName();
        }

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String creatorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId(batchId);
        summary.setLoanBookingType(LoanBookingType.INTEREST_RATE_MODIFICATION);
        summary.setTotalCount(rows.size());
        summary.setSuccessfulCount(0);
        summary.setFailedCount(0);
        summary.setTotalAmount(BigDecimal.ZERO);
        summary.setStatus(BulkUploadStatus.VALIDATING.name());
        summary.setLoanType(loanType);
        summary.setFileName(fileName);
        summary.setFileId(fileId);
        summary.setFileUrl(fileUrl);
        summary.setUploadFileName(uploadFileName);
        summary.setCreatedBy(creatorFullName);
        summary.setCreatedById(userProfile.getId());
        summary.setDateCreated(getCurrentTimestamp());

        return bulkLoanSummaryRepository.save(summary);
    }

    private String buildBulkInterestChangeUploadFilename(String batchId, String originalFilename) {
        String ext = ".csv";
        if (originalFilename != null) {
            int dot = originalFilename.lastIndexOf('.');
            if (dot >= 0 && dot < originalFilename.length() - 1) {
                ext = originalFilename.substring(dot).toLowerCase();
            }
        }
        String ts = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        return "BULK_INTEREST_CHANGE_" + batchId + "_" + ts + ext;
    }

    public ResponseBodyWrapperDto<LoanUploadResponse> getInitialValidationResponse(List<LoanInterestRateDtoV2> rows, String batchId) {
        List<LoanUploadResponse.FailedLoanUpload> failedRecords = new ArrayList<>();
        for (LoanInterestRateDtoV2 row : rows) {
            if (!row.isValid()) {
                failedRecords.add(LoanUploadResponse.FailedLoanUpload.builder()
                        .accountNumber(row.getLoanAccount())
                        .customerId(null)
                        .failureReason(row.getReason())
                        .build());
            }

        }
        String message = String.format("Processed %d bulk interest update requests: %d successful, %d failed. Processing pending requests asynchronously in the background.",
                rows.size(), rows.size() - failedRecords.size(), failedRecords.size());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), LoanUploadResponse.builder()
                .batchId(batchId)
                .totalCount(rows.size())
                .successCount(rows.size() - failedRecords.size())
                .failedCount(failedRecords.size())
                .message(message)
                .failedRecords(failedRecords)
                .build());
    }

    @Transactional
    @Async
    public void processBulkLoanInterestRates(List<LoanInterestRateDtoV2> rows,
                                             BulkLoanSummaryModel summary,
                                             LoanTypesEnum loanType
    ) throws IOException {
        log.info("Starting bulk interest rate update for batchId: {} - inside validateBulkLoanInterestRates method", summary.getBatchId());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        String creatorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        List<LoanInterestUploadModel> loanInterestUploadModels = new ArrayList<>();
        LoanModel loan = null;
        try {
            int validCount = 0;
            int invalidCount = 0;
            for (LoanInterestRateDtoV2 dto : rows) {
                if (dto.isValid()) {
                    List<String> errors = new ArrayList<>();

                    loan = fetchLoan(dto.getLoanAccount());

                    if (loan == null) {
                        log.error("Loan account {} not found or not in DISBURSED status, skipping.", dto.getLoanAccount());
                        errors.add("Loan account not found or not in DISBURSED status");
                        dto.setValid(false);
                        dto.setMessage("failed");
                        dto.setReason(String.join(";", errors));
                        loanInterestUploadModels.add(buildRecord(dto, userProfile, summary.getBatchId(), creatorFullName, loan, LoanStatus.FAILED));
                        invalidCount++;
                        continue;
                    }

                    if (loan.getProductTypeName() == null || !loan.getProductTypeName().equalsIgnoreCase(loanType.name())) {
                        errors.add(String.format("Product type (%s) does not match the specified loan type (%s)",
                                loan.getProductTypeName(), loanType.name()));
                    }


                    if (dto.getInterestRate().compareTo(loan.getInterestRate()) != 0) {
                        errors.add("Interest rate mismatch: provided interest rate is " + dto.getInterestRate() + " but loan current interest rate is " + loan.getInterestRate() + "; New interest rate cannot be the same as the current interest rate");
                    }

                    if (isSameInterestRate(loan.getInterestRate(), dto.getNewInterestRate())) {
                        errors.add("New interest rate cannot be the same as the current interest rate");
                    }

                    // Validate interest rate limit and only proceed if valid
                    validateMaxProductInterestLimitForBulkLoan(loan, dto.getNewInterestRate(), errors);

                    // Moratorium
                    try {
                        validateInterestRateChange(loan, CommonUtil.businessDate(camsService), errors);
                    } catch (Exception e) {
                        errors.add(e.getMessage());
                    }

                    if (!errors.isEmpty()) {
                        dto.setValid(false);
                        dto.setMessage("failed");
                        dto.setReason(String.join(";", errors));
                        loanInterestUploadModels.add(buildRecord(dto, userProfile, summary.getBatchId(), creatorFullName, loan, LoanStatus.FAILED));
                        invalidCount++;
                    } else {
                        loanInterestUploadModels.add(buildRecord(dto, userProfile, summary.getBatchId(), creatorFullName, loan, LoanStatus.SUCCESSFUL));

                        validCount++;
                    }

                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                            "Request interest rate modification from " + loan.getInterestRate() + "to " + dto.getInterestRate(), "", "", "", loan.getLoanId().toString(),
                            loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                            httpServletRequest);

                    commonUtil.logLoanActivities(loan.getLoanId(), "INTEREST RATE MODIFICATION REQUEST",
                            "Interest rate modification request initiated by " + userProfile.getFirstname(), userProfile,
                            "REVIEW", loanActivityRepository);
                } else {
                    loanInterestUploadModels.add(buildRecord(dto, userProfile, summary.getBatchId(), creatorFullName, loan, LoanStatus.FAILED));
                    invalidCount++;
                }
            }

            loanInterestUploadRepository.saveAllAndFlush(loanInterestUploadModels);

            updateBulkLoanSummary(summary, validCount, invalidCount, userProfile, creatorFullName);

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

    private void updateBulkLoanSummary(BulkLoanSummaryModel summary,
                                       int validCount, int invalidCount,
                                       UserProfileDto userProfile,
                                       String creatorFullName) {


        summary.setSuccessfulCount(validCount);
        summary.setFailedCount(invalidCount);
        summary.setStatus(validCount > 0 ? BulkUploadStatus.VALIDATED.name() : BulkUploadStatus.FAILED.name());
        summary.setLastModifiedBy(creatorFullName);
        summary.setLastModifiedById(userProfile.getId());
        summary.setLastModifiedDate(getCurrentTimestamp());
        summary.setDateUpdated(getCurrentTimestamp());

        bulkLoanSummaryRepository.save(summary);
    }

    public void validateInterestRateChange(
            LoanModel loan,
            LocalDate businessDate, List<String> errors) {

        LocalDate loanEffectiveDate = loan.getInterestValueScheduledDate()
                .toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        // Rule 3: Interest rate change date must be after loan effective date
        if (!businessDate.isAfter(loanEffectiveDate)) {
            errors.add("Interest rate change date must be after loan effective date");
        }

        // Rule 4: Check moratorium
        if (loan.getIsMoratoriumReq()) {
            if (loan.getMoratoriumValue() != null && loan.getMoratoriumValue() > 0) {

                LocalDate moratoriumEndDate = calculateMoratoriumEndDate(loan);

                if (!businessDate.isAfter(moratoriumEndDate)) {
                    errors.add("Loan is still within moratorium period until " + moratoriumEndDate);
                }
            }
        }

        LocalDate maturityDate = loan.getLoanMaturityDate().toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        if (businessDate.isAfter(maturityDate)) {
            errors.add("Interest rate change date cannot be after loan maturity date");
        }
    }

    public LoanRateValidationResult validateInterestRateChange(
            LoanModel loan,
            LocalDate businessDate) {

        LoanRateValidationResult result = new LoanRateValidationResult();

        LocalDate interestRateChangeDate = businessDate;

        LocalDate loanEffectiveDate = loan.getInterestValueScheduledDate()
                .toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();


        // Rule 3: Interest rate change date must be after loan effective date
        if (!interestRateChangeDate.isAfter(loanEffectiveDate)) {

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

        LocalDate maturityDate = loan.getLoanMaturityDate().toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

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


    private LocalDate calculateMoratoriumEndDate(LoanModel loan) {

        LocalDate startDate = loan.getInterestValueScheduledDate()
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

    private LoanInterestUploadModel buildRecord(LoanInterestRateDtoV2 dto,
                                                UserProfileDto userProfile,
                                                String batchId,
                                                String creatorFullName,
                                                LoanModel loan,
                                                LoanStatus loanStatus) {
        LoanInterestUploadModel entity = new LoanInterestUploadModel();

        entity.setBatchId(batchId);
        entity.setLoanAccount(dto.getLoanAccount());
        entity.setInterestRate(dto.getInterestRate());
        entity.setNewInterestRate(dto.getNewInterestRate());
        entity.setCustomerId(loan == null ? "" : loan.getCustomerId());
        entity.setCustomerNumber(loan == null ? "" : loan.getAcctNo());
        entity.setCustomerName(loan == null ? "" : loan.getCustomerName());
        entity.setValid(dto.isValid());
        entity.setMessage(dto.getMessage());
        entity.setReason(dto.getReason());

        entity.setCreatedById(userProfile.getId());
        entity.setCreatedBy(creatorFullName);
        entity.setDateCreated(getCurrentTimestamp());

        entity.setRequestStatus(LoanStatus.VALIDATED);
        entity.setStatus(loanStatus);
        entity.setApplicationStage(LoanActivityState.INITIATED);
        entity.setLastModifiedBy(creatorFullName);
        entity.setLastModifiedById(userProfile.getId());
        entity.setLastModifiedDate(getCurrentTimestamp());

        return entity;
    }

    private LoanModel fetchLoan(String loanAccount) {
        return loanRepository.findByLoanAccountAndStatus(loanAccount, LoanStatus.DISBURSED)
                .orElse(null);
    }

    private void updateLoanInterestRate(LoanModel loan, BigDecimal newInterestRate) {
        loan.setInterestRate(newInterestRate);
        loanRepository.save(loan);
        log.info("Updated interest rate for loan account: {} to {}%", loan.getLoanAccount(), newInterestRate);
    }

    private void validateInterestRateHasChanged(BigDecimal oldInterestRate, BigDecimal newInterestRate) {
        if (isSameInterestRate(oldInterestRate, newInterestRate)) {
            throw new BadRequestException("New interest rate cannot be the same as the current interest rate");
        }
    }

    private boolean isSameInterestRate(BigDecimal oldInterestRate, BigDecimal newInterestRate) {
        return oldInterestRate != null && newInterestRate != null && oldInterestRate.compareTo(newInterestRate) == 0;
    }

    private void validateMaxProductInterestLimitForBulkLoan(LoanModel loan, BigDecimal newInterestRate, List<String> errors) {
        Optional<ProductModel> productOpt = getProductForLoan(loan);

        if (productOpt.isEmpty()) {
            log.error("Product (ID: {}) is inactive or not found for loan account: {}", loan.getProductId(), loan.getLoanAccount());
            errors.add("Product (ID: " + loan.getProductId() + ") is inactive or not found for loan account: " + loan.getLoanAccount());
            return;
        }
        ProductModel product = productOpt.get();
        log.info("Product data retrieved with max interest rate of: {}", product.getMaxInterestRate());

        if (product.getMaxInterestRate() != null) {
            if (isInterestRateExceedingLimit(newInterestRate, product.getMaxInterestRate())) {
                log.error("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(), newInterestRate, product.getMaxInterestRate());
                errors.add("Interest rate update failed for loan account: " + loan.getLoanAccount() + ". New rate " + newInterestRate + "% exceeds max allowed " + product.getMaxInterestRate() + "% for product");
            }
        } else {
            if (isInterestRateExceedingLimit(newInterestRate, BigDecimal.ZERO)) {
                log.error("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(), newInterestRate, BigDecimal.ZERO);
                errors.add("Interest rate update failed for loan account: " + loan.getLoanAccount() + ". New rate " + newInterestRate + "% exceeds max allowed " + BigDecimal.ZERO + "% for product");
            }
        }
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


    public ResponseBodyWrapperDto<Page<LoanInterestUploadModel>> getBatchRecords(
            BulkLoanSearchCriteria searchCriteria,
            boolean includeDeleted,
            Pageable pageable) {
        try {
            String batchId = searchCriteria.getBatchId();
            log.info("Retrieving batch details for batchId: {}, includeDeleted: {}, filters: statuses={}, customerId={}, accountNumber={}, productName={}",
                    batchId, includeDeleted, searchCriteria.getStatuses(), searchCriteria.getCustomerId(),
                    searchCriteria.getAccountNumber(), searchCriteria.getProductName());

            // Get all items in the batch using Specification for filtering
            Page<LoanInterestUploadModel> items;

            // Build specification with filters
            Specification<LoanInterestUploadModel> spec = BulkInterestUpdateRequestSpecification.withSearchCriteria(searchCriteria);

            // Add isDeleted filter
            if (!includeDeleted) {
                spec = spec.and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("isDeleted"), false));
            }

            items = loanInterestUploadRepository.findAll(spec, pageable);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), items);
        } catch (Exception e) {
            log.error("Exception in getBatchRecords: ", e);
            throw new BadRequestException("Could not get batch records. Please try again.");
        }
    }


    public ResponseBodyWrapperDto<BulkInterestBatchResponse> getBatchRecordsByBatchId(
            BulkLoanSearchCriteria searchCriteria, boolean includeDeleted) {

        String batchId = searchCriteria.getBatchId();
        log.info("Retrieving batch details for batchId: {}, includeDeleted: {}, filters: statuses={}, customerId={}, accountNumber={}, productName={}",
                batchId, includeDeleted, searchCriteria.getStatuses(), searchCriteria.getCustomerId(),
                searchCriteria.getAccountNumber(), searchCriteria.getProductName());

        BulkLoanSummaryModel summary = bulkLoanSummaryRepository.findByBatchId(batchId)
                .orElseThrow(() -> new BadRequestException("Batch not found with ID: " + batchId));

        if (!LoanBookingType.INTEREST_RATE_MODIFICATION.equals(summary.getLoanBookingType())) {
            throw new BadRequestException("Incorrect batch batch id for loan booking type");
        }

        // Build specification with filters
        Specification<LoanInterestUploadModel> spec = BulkInterestUpdateRequestSpecification.withSearchCriteria(searchCriteria);

        // Add isDeleted filter
        if (!includeDeleted) {
            spec = spec.and((root, query, criteriaBuilder) ->
                    criteriaBuilder.equal(root.get("isDeleted"), false));
        }

        List<LoanInterestUploadModel> items = loanInterestUploadRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "dateCreated"));
        List<BulkInterestBatchResponse.BatchItem> responseItems = items.stream()
                .map(BulkInterestBatchResponse.BatchItem::fromEntity)
                .toList();

        return new ResponseBodyWrapperDto<>(
                createResponseStatusDto(),
                BulkInterestBatchResponse.builder()
                        .summary(BulkInterestBatchResponse.BatchSummary.fromEntity(summary))
                        .items(responseItems)
                        .build()
        );
    }

    public ResponseBodyWrapperDto<BatchStatusResponse> getBatchStatus(String batchId) {
        try {
            BulkLoanSummaryModel batch =
                    bulkLoanSummaryRepository.findByBatchId(batchId)
                            .orElseThrow(() ->
                                    new RuntimeException("Batch not found"));

            long countOfProcessedRecords = loanInterestUploadRepository
                    .countByBatchIdAndProcessedTrueAndIsDeletedFalse(batchId);

            BatchStatusResponse response = getStatusResponse(batch, countOfProcessedRecords);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);
        } catch (Exception e) {
            log.error("Exception in getBatchStatus: ", e);
            throw new BadRequestException("Could not get batch status. Please try again.");
        }
    }

    private BatchStatusResponse getStatusResponse(BulkLoanSummaryModel batch, long processedRecords) {
        BatchStatusResponse response = new BatchStatusResponse();

        response.setBatchId(batch.getBatchId());
        response.setFileId(batch.getFileId());
        response.setLoanType(batch.getLoanType());
        response.setLoanBookingType(batch.getLoanBookingType());
        response.setTotalRecords(batch.getTotalCount());
        response.setProcessedRecords(processedRecords);
        response.setValidRecords(batch.getSuccessfulCount());
        response.setInvalidRecords(batch.getFailedCount());
        response.setStatus(batch.getStatus());
        return response;
    }


    @Transactional
    public ResponseBodyWrapperDto<String> updateRecordById(UUID id, LoanInterestRequestUpdateDto request) {
        try {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String actorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

            LoanInterestUploadModel loanInterestUploadModel =
                    loanInterestUploadRepository
                            .findByRequestIdAndIsDeletedFalse(id).orElseThrow(() ->
                                    new NotFoundException("Record not found"));

            if (loanInterestUploadModel.isProcessed()) {
                throw new BadRequestException("Record has been processed");
            }

            boolean requestIsValid = true;
            String message = "pass";
            String reason = "";
            LoanModel loan = fetchLoan(request.getLoanAccount());

            if (loan == null) {
                requestIsValid = false;
                message = "failed";
                reason = "Loan account not found or not in DISBURSED status";
            }

            if (requestIsValid && isSameInterestRate(loan.getInterestRate(), request.getNewInterestRate())) {
                requestIsValid = false;
                message = "failed";
                reason = "New interest rate cannot be the same as the current interest rate";
            }

            // Validate interest rate limit and only proceed if valid
            if (requestIsValid && !validateMaxProductInterestLimitForBulkLoan(loan, request.getNewInterestRate())) {
                requestIsValid = false;
                message = "failed";
                reason = "Skipping loan account due to interest rate validation failure";
            }

            // Moratorium
            LoanRateValidationResult validation = requestIsValid
                    ? validateInterestRateChange(loan, CommonUtil.businessDate(camsService))
                    : new LoanRateValidationResult();

            if (requestIsValid && !validation.isValid()) {
                requestIsValid = false;
                message = validation.getMessage();
                reason = validation.getReason();
            }

            loanInterestUploadModel.setLoanAccount(request.getLoanAccount());
            loanInterestUploadModel.setInterestRate(request.getInterestRate());
            loanInterestUploadModel.setNewInterestRate(request.getNewInterestRate());
            loanInterestUploadModel.setMessage(message);
            loanInterestUploadModel.setReason(reason);
            loanInterestUploadModel.setValid(requestIsValid);

            loanInterestUploadModel.setLastModifiedBy(actorFullName);
            loanInterestUploadModel.setLastModifiedById(userProfile.getId());
            loanInterestUploadModel.setLastModifiedDate(getCurrentTimestamp());

            loanInterestUploadRepository.saveAndFlush(loanInterestUploadModel);

            Optional<BulkLoanSummaryModel> optBulkLoanSummary =
                    bulkLoanSummaryRepository.findByBatchId(loanInterestUploadModel.getBatchId());

            if (optBulkLoanSummary.isPresent()) {
                BulkLoanSummaryModel bulkLoanSummaryModel = optBulkLoanSummary.get();
                if (loanInterestUploadModel.isValid() && !requestIsValid) {
                    bulkLoanSummaryModel.setSuccessfulCount(bulkLoanSummaryModel.getSuccessfulCount() - 1);
                    bulkLoanSummaryModel.setFailedCount(bulkLoanSummaryModel.getFailedCount() + 1);
                    bulkLoanSummaryModel.setLastModifiedDate(getCurrentTimestamp());
                    bulkLoanSummaryModel.setLastModifiedBy(actorFullName);
                    bulkLoanSummaryModel.setLastModifiedById(userProfile.getId());
                    bulkLoanSummaryRepository.saveAndFlush(bulkLoanSummaryModel);
                }

                if (!loanInterestUploadModel.isValid() && requestIsValid) {
                    bulkLoanSummaryModel.setSuccessfulCount(bulkLoanSummaryModel.getSuccessfulCount() + 1);
                    bulkLoanSummaryModel.setFailedCount(bulkLoanSummaryModel.getFailedCount() - 1);
                    bulkLoanSummaryModel.setLastModifiedDate(getCurrentTimestamp());
                    bulkLoanSummaryModel.setLastModifiedBy(actorFullName);
                    bulkLoanSummaryModel.setLastModifiedById(userProfile.getId());
                    bulkLoanSummaryRepository.saveAndFlush(bulkLoanSummaryModel);
                }
            }

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Update Successful");
        } catch (Exception e) {
            log.error("Exception in updateRecordById: ", e);
            throw new BadRequestException("Could not update record. Please try again.");
        }
    }

    @Transactional
    public ResponseBodyWrapperDto<String> deleteLoanInterestUpdateRequest(DeleteBulkLoanRequest request) {

        if (request.getRequestIds() == null || request.getRequestIds().isEmpty()) {
            throw new BadRequestException("No request IDs provided for deletion");
        }

        log.info("Soft deleting {} bulk loan request(s)", request.getRequestIds().size());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String actorFullName = String.format("%s %s",
                userProfile.getFirstname(), userProfile.getLastname());

        List<LoanInterestUploadModel> records =
                loanInterestUploadRepository
                        .findByRequestIdInAndIsDeletedFalse(request.getRequestIds());

        if (records.isEmpty()) {
            throw new BadRequestException("No records found with provided IDs");
        }

        // Validate + mark for deletion
        validateAndMarkForDeletion(records, userProfile, actorFullName);

        // Save records
        loanInterestUploadRepository.saveAll(records);

        // Update summary ONCE per batch
        updateBatchSummaryAfterDeletion(records, userProfile, actorFullName);

        String message = String.format("%d request(s) deleted successfully", records.size());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), message);
    }

    @Transactional
    public ResponseBodyWrapperDto<BulkLoanApprovalResponse> submitForApproval(BulkInterestUpdateReviewRequest request) {
        try {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String actorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

            BulkLoanSummaryModel bulkLoanSummaryModel =
                    bulkLoanSummaryRepository
                            .findByBatchIdAndStatusAndLoanBookingTypeAndIsDeletedFalse(request.getBatchId(),
                                    BulkUploadStatus.VALIDATED.name(),
                                    LoanBookingType.INTEREST_RATE_MODIFICATION)
                            .orElseThrow(() ->
                                    new NotFoundException("Batch not found. Batch ID: " + request.getBatchId()));

            if (!LoanBookingType.INTEREST_RATE_MODIFICATION.equals(bulkLoanSummaryModel.getLoanBookingType())) {
                throw new BadRequestException("Incorrect batch batch id for loan booking type");
            }

            List<LoanInterestUploadModel> loanInterestUploadModels =
                    loanInterestUploadRepository
                            .findAllByBatchIdAndIsValidTrueAndIsDeletedFalseAndProcessedFalse(request.getBatchId());

            if (loanInterestUploadModels.isEmpty()) {
                throw new NotFoundException("No validated bulk interest change requests found for this batch. Batch ID: " + request.getBatchId());
            }

            loanInterestUploadModels.forEach(item ->
                    buildLoanInterestModelForReview(item, userProfile, actorFullName));

            loanInterestUploadRepository.saveAll(loanInterestUploadModels);

            bulkLoanSummaryModel.setStatus(BulkUploadStatus.PENDING_APPROVAL.name());
            bulkLoanSummaryModel.setLastModifiedDate(getCurrentTimestamp());
            bulkLoanSummaryModel.setLastModifiedBy(actorFullName);
            bulkLoanSummaryModel.setLastModifiedById(userProfile.getId());

            bulkLoanSummaryRepository.save(bulkLoanSummaryModel);

            if (Boolean.TRUE.equals(userProfile.getIs_superuser())) {

                BulkInterestUpdateApprovalRequest approveRequestDto = new BulkInterestUpdateApprovalRequest();
                approveRequestDto.setStatus(ApprovalStatus.APPROVE.name());
                approveRequestDto.setBatchId(request.getBatchId());
                approveRequestDto.setComment(request.getComment());
                return approveBatch(approveRequestDto);
            }

            String message = String.format("Review initiated for %d bulk interest update requests. Pending approval.",
                    loanInterestUploadModels.size());

            return new ResponseBodyWrapperDto<>(
                    createResponseStatusDto(),
                    BulkLoanApprovalResponse.builder()
                            .batchId(request.getBatchId())
                            .totalCount(loanInterestUploadModels.size())
                            .approvedCount(0)
                            .failedCount(0)
                            .message(message)
                            .build());
        } catch (
                Exception e) {
            log.error("Exception in submitForApproval: ", e);
            throw e;
        }
    }

    private void buildLoanInterestModelForReview(LoanInterestUploadModel loanInterestUploadModel,
                                                 UserProfileDto userProfile, String actorFullName) {
        loanInterestUploadModel.setRequestStatus(LoanStatus.PENDING_APPROVAL);
        loanInterestUploadModel.setApplicationStage(LoanActivityState.IN_REVIEW);
        loanInterestUploadModel.setLastModifiedBy(actorFullName);
        loanInterestUploadModel.setLastModifiedById(userProfile.getId());
        loanInterestUploadModel.setLastModifiedDate(getCurrentTimestamp());
    }


    @Transactional
    public ResponseBodyWrapperDto<String> withdrawBatch(String id) {
        try {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String actorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

            BulkLoanSummaryModel bulkLoanSummaryModel =
                    bulkLoanSummaryRepository
                            .findByBatchIdAndStatusAndLoanBookingTypeAndIsDeletedFalse(id,
                                    BulkUploadStatus.VALIDATED.name(),
                                    LoanBookingType.INTEREST_RATE_MODIFICATION)
                            .orElseThrow(() ->
                                    new NotFoundException("Batch not found"));

            List<LoanInterestUploadModel> loanInterestUploadModels =
                    loanInterestUploadRepository
                            .findAllByBatchIdAndIsValidTrueAndIsDeletedFalseAndProcessedFalse(id);

            if (loanInterestUploadModels.isEmpty()) {
                throw new NotFoundException("Batch records does not exist");
            }

            loanInterestUploadModels.forEach(item ->
                    buildLoanInterestModelForWithdrawal(item, userProfile, actorFullName));

            loanInterestUploadRepository.saveAllAndFlush(loanInterestUploadModels);

            bulkLoanSummaryModel.setStatus(BulkUploadStatus.WITHDRAWN.name());
            bulkLoanSummaryModel.setLastModifiedDate(getCurrentTimestamp());
            bulkLoanSummaryModel.setLastModifiedBy(actorFullName);
            bulkLoanSummaryModel.setLastModifiedById(userProfile.getId());

            bulkLoanSummaryRepository.saveAndFlush(bulkLoanSummaryModel);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Successful");
        } catch (
                Exception e) {
            log.error("Exception in withdrawBatch: ", e);
            throw new BadRequestException("Could not withdraw batch. Please try again.");
        }
    }

    private void buildLoanInterestModelForWithdrawal(LoanInterestUploadModel loanInterestUploadModel,
                                                     UserProfileDto userProfile, String actorFullName) {
        loanInterestUploadModel.setRequestStatus(LoanStatus.CLOSED_WITHDRAWN);
        loanInterestUploadModel.setStatus(LoanStatus.FAILED);
        loanInterestUploadModel.setApplicationStage(LoanActivityState.RETRIEVE);
        loanInterestUploadModel.setLastModifiedBy(actorFullName);
        loanInterestUploadModel.setLastModifiedById(userProfile.getId());
        loanInterestUploadModel.setLastModifiedDate(getCurrentTimestamp());
    }

    @Transactional
    public ResponseBodyWrapperDto<String> deleteBulkLoanInterestUpdateRequest(String id) {
        try {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String actorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

            BulkLoanSummaryModel bulkLoanSummaryModel =
                    bulkLoanSummaryRepository
                            .findByBatchIdAndStatusAndLoanBookingTypeAndIsDeletedFalse(id,
                                    BulkUploadStatus.VALIDATED.name(),
                                    LoanBookingType.INTEREST_RATE_MODIFICATION)
                            .orElseThrow(() ->
                                    new NotFoundException("Batch not found"));

            List<LoanInterestUploadModel> loanInterestUploadModels =
                    loanInterestUploadRepository
                            .findAllByBatchIdAndIsValidTrueAndIsDeletedFalseAndProcessedFalse(id);

            if (loanInterestUploadModels.isEmpty()) {
                throw new NotFoundException("Batch records does not exist");
            }

            loanInterestUploadModels.forEach(item ->
                    buildLoanInterestModelForDelete(item, userProfile, actorFullName));

            loanInterestUploadRepository.saveAllAndFlush(loanInterestUploadModels);

            bulkLoanSummaryModel.setIsDeleted(true);
            bulkLoanSummaryModel.setDeletedBy(actorFullName);
            bulkLoanSummaryModel.setDeletedById(userProfile.getId());
            bulkLoanSummaryModel.setDeletedDate(getCurrentTimestamp());
            bulkLoanSummaryModel.setLastModifiedDate(getCurrentTimestamp());
            bulkLoanSummaryModel.setLastModifiedBy(actorFullName);
            bulkLoanSummaryModel.setLastModifiedById(userProfile.getId());

            bulkLoanSummaryRepository.saveAndFlush(bulkLoanSummaryModel);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Batch Deleted");
        } catch (
                Exception e) {
            log.error("Exception in deleteBulkLoanInterestUpdateRequest: ", e);
            throw new BadRequestException("Could not delete batch. Please try again.");
        }
    }

    private void validateAndMarkForDeletion(List<LoanInterestUploadModel> records,
                                            UserProfileDto userProfile,
                                            String actorFullName) {

        for (LoanInterestUploadModel record : records) {

            if (!Objects.equals(record.getCreatedById(), userProfile.getId())) {
                throw new BadRequestException("You cannot delete a request you did not initiate");
            }

            if (record.isProcessed()) {
                throw new BadRequestException("Cannot delete a processed record");
            }

            record.setDeleted(true);
            record.setDeleteBy(actorFullName);
            record.setDeletedById(userProfile.getId());
            record.setDeletedDate(getCurrentTimestamp());
            record.setLastModifiedBy(actorFullName);
            record.setLastModifiedById(userProfile.getId());
            record.setLastModifiedDate(getCurrentTimestamp());
        }
    }

    private void buildLoanInterestModelsForDelete(List<LoanInterestUploadModel> loanInterestUploadModels,
                                                  UserProfileDto userProfile, String actorFullName) {
        for (LoanInterestUploadModel loanInterestUploadModel : loanInterestUploadModels) {
            if (!Objects.equals(loanInterestUploadModel.getCreatedById(), userProfile.getId())) {
                throw new BadRequestException("Deletion denied! You cannot delete a request that you did not initiate.");
            }

            if (loanInterestUploadModel.isProcessed()) {
                throw new BadRequestException("Cannot delete a processed record");
            }

            loanInterestUploadModel.setDeleted(true);
            loanInterestUploadModel.setDeleteBy(actorFullName);
            loanInterestUploadModel.setDeletedById(userProfile.getId());
            loanInterestUploadModel.setDeletedDate(getCurrentTimestamp());
            loanInterestUploadModel.setLastModifiedBy(actorFullName);
            loanInterestUploadModel.setLastModifiedById(userProfile.getId());
            loanInterestUploadModel.setLastModifiedDate(getCurrentTimestamp());

            Optional<BulkLoanSummaryModel> opt = bulkLoanSummaryRepository.findByBatchId(loanInterestUploadModel.getBatchId());

            if (opt.isPresent()) {
                BulkLoanSummaryModel bulkLoanSummaryModel = opt.get();
                bulkLoanSummaryModel.setTotalCount(bulkLoanSummaryModel.getTotalCount() - 1);
                bulkLoanSummaryModel.setLastModifiedDate(getCurrentTimestamp());
                bulkLoanSummaryModel.setLastModifiedBy(actorFullName);
                bulkLoanSummaryModel.setLastModifiedById(userProfile.getId());
                if (loanInterestUploadModel.isValid()) {
                    bulkLoanSummaryModel.setSuccessfulCount(bulkLoanSummaryModel.getSuccessfulCount() - 1);
                } else {
                    bulkLoanSummaryModel.setFailedCount(bulkLoanSummaryModel.getFailedCount() - 1);
                }
                bulkLoanSummaryRepository.saveAndFlush(bulkLoanSummaryModel);
            }
        }

    }

    private void updateBatchSummaryAfterDeletion(List<LoanInterestUploadModel> records,
                                                 UserProfileDto userProfile,
                                                 String actorFullName) {

        // Group by batchId
        Map<String, List<LoanInterestUploadModel>> grouped =
                records.stream().collect(Collectors.groupingBy(LoanInterestUploadModel::getBatchId));

        for (Map.Entry<String, List<LoanInterestUploadModel>> entry : grouped.entrySet()) {

            String batchId = entry.getKey();
            List<LoanInterestUploadModel> batchRecords = entry.getValue();

            BulkLoanSummaryModel summary =
                    bulkLoanSummaryRepository.findByBatchId(batchId)
                            .orElseThrow(() -> new BadRequestException("Batch not found: " + batchId));

            long totalToRemove = batchRecords.size();
            long validToRemove = batchRecords.stream().filter(LoanInterestUploadModel::isValid).count();
            long invalidToRemove = totalToRemove - validToRemove;

            // Safe decrement
            summary.setTotalCount(Math.max(0, summary.getTotalCount() - (int) totalToRemove));
            summary.setSuccessfulCount(Math.max(0, summary.getSuccessfulCount() - (int) validToRemove));
            summary.setFailedCount(Math.max(0, summary.getFailedCount() - (int) invalidToRemove));

            summary.setLastModifiedBy(actorFullName);
            summary.setLastModifiedById(userProfile.getId());
            summary.setLastModifiedDate(getCurrentTimestamp());

            bulkLoanSummaryRepository.save(summary);
        }
    }

    private void buildLoanInterestModelForDelete(LoanInterestUploadModel loanInterestUploadModel,
                                                 UserProfileDto userProfile, String actorFullName) {
        loanInterestUploadModel.setDeleted(true);
        loanInterestUploadModel.setDeleteBy(actorFullName);
        loanInterestUploadModel.setDeletedById(userProfile.getId());
        loanInterestUploadModel.setDeletedDate(getCurrentTimestamp());
        loanInterestUploadModel.setLastModifiedBy(actorFullName);
        loanInterestUploadModel.setLastModifiedById(userProfile.getId());
        loanInterestUploadModel.setLastModifiedDate(getCurrentTimestamp());
    }


    public ResponseBodyWrapperDto<List<BatchStatusResponse>> getPendingBatch() {
        try {
            List<BulkLoanSummaryModel> batches =
                    bulkLoanSummaryRepository
                            .findAllByStatusAndLoanBookingTypeAndIsDeletedFalse(
                                    BulkUploadStatus.PENDING_APPROVAL.name(),
                                    LoanBookingType.INTEREST_RATE_MODIFICATION);

            if (batches == null || batches.isEmpty()) {
                throw new NotFoundException("No pending interest rate change!");
            }
            List<BatchStatusResponse> responses = new ArrayList<>();
            for (BulkLoanSummaryModel batch : batches) {
                long countOfProcessedRecords = loanInterestUploadRepository
                        .countByBatchIdAndProcessedTrueAndIsDeletedFalse(batch.getBatchId());

                BatchStatusResponse response = getStatusResponse(batch, countOfProcessedRecords);

                responses.add(response);
            }
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responses);
        } catch (Exception e) {
            log.error("Exception in getPendingBatch: ", e);
            throw new BadRequestException("Could not get pending batch. Please try again.");
        }
    }


    @Transactional
    public ResponseBodyWrapperDto<BulkLoanApprovalResponse> approveBatch(BulkInterestUpdateApprovalRequest request) {
        log.info("Starting Bulk interest rate update approval for batch id: {} - inside approveBatch method",
                request.getBatchId());
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        try {
            BulkLoanSummaryModel bulkLoanSummaryModel =
                    bulkLoanSummaryRepository
                            .findByBatchIdAndStatusAndLoanBookingTypeAndIsDeletedFalse(request.getBatchId(),
                                    BulkUploadStatus.PENDING_APPROVAL.name(),
                                    LoanBookingType.INTEREST_RATE_MODIFICATION)
                            .orElseThrow(() ->
                                    new NotFoundException("Batch not found"));

            List<LoanInterestUploadModel> loanInterestUploadModels =
                    loanInterestUploadRepository
                            .findAllByBatchIdAndIsValidTrueAndIsDeletedFalseAndProcessedFalse(request.getBatchId());

            if (loanInterestUploadModels.isEmpty()) {
                return new ResponseBodyWrapperDto<>(
                        createResponseStatusDto(),
                        BulkLoanApprovalResponse.builder()
                                .batchId(request.getBatchId())
                                .totalCount(0)
                                .approvedCount(0)
                                .failedCount(0)
                                .message("No pending bulk interest change requests found for this batch")
                                .build()
                );
            }

            String batchStatus = request.getStatus().equalsIgnoreCase("APPROVE")
                    ? BulkUploadStatus.APPROVING.name()
                    : BulkUploadStatus.REJECTING.name();

            String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());

            updateBatchStatus(bulkLoanSummaryModel, userProfileDto, batchStatus);

            loanInterestUploadModels.forEach(item
                    -> updateLoanInterestUpdateRequest(item,
                    request.getComment(), userProfileDto));

            loanInterestUploadRepository.saveAll(loanInterestUploadModels);

            String action = "";
            switch (request.getStatus().toUpperCase()) {
                case "APPROVE":
                    action = "approval";
                    asyncLoanUpdateService.processBatchApproval(bulkLoanSummaryModel, loanInterestUploadModels, userProfileDto, auditMetaInfoDto, httpServletRequest);
                    break;
                case "REJECT":
                    action = "rejection";
                    asyncLoanUpdateService.processBatchRejection(bulkLoanSummaryModel, loanInterestUploadModels, userProfileDto, auditMetaInfoDto, httpServletRequest);
                    break;
                default:
                    throw new BadRequestException("Invalid approval status. Must be APPROVE or REJECT");
            }

            String message = "Bulk interest change request " + action + " has started asynchronously";
            return new ResponseBodyWrapperDto<>(
                    createResponseStatusDto(),
                    BulkLoanApprovalResponse.builder()
                            .batchId(request.getBatchId())
                            .totalCount(loanInterestUploadModels.size())
                            .approvedCount(0)
                            .failedCount(0)
                            .message(message)
                            .reviewedBy(reviewerFullName)
                            .reviewedById(userProfileDto.getId())
                            .reviewedDate(new Timestamp(System.currentTimeMillis()))
                            .build()
            );

        } catch (Exception ex) {

            log.info(
                    "LoanUpdateService | approveBatch : Interest rate change review failed | error message : {}",
                    ex.getMessage(), ex);
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Approved interest rate modification", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        "", "",
                        "", "",
                        "", httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanUpdateService | approveBatch : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw ex;
        }
    }

    @Transactional
    public ResponseBodyWrapperDto<String> rejectBatch(String batchId) {
        log.info("Starting Bulk interest rate update rejection for batch id: {} - inside rejectBatch method",
                batchId);
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        try {
            BulkLoanSummaryModel bulkLoanSummaryModel =
                    bulkLoanSummaryRepository
                            .findByBatchIdAndStatusAndLoanBookingTypeAndIsDeletedFalse(batchId,
                                    BulkUploadStatus.PENDING_APPROVAL.name(),
                                    LoanBookingType.INTEREST_RATE_MODIFICATION)
                            .orElseThrow(() ->
                                    new NotFoundException("Batch not found"));

            List<LoanInterestUploadModel> loanInterestUploadModels =
                    loanInterestUploadRepository
                            .findAllByBatchIdAndIsValidTrueAndIsDeletedFalseAndProcessedFalse(batchId);

            if (loanInterestUploadModels.isEmpty()) {
                throw new NotFoundException("Batch records does not exist");
            }

            updateBatchStatus(bulkLoanSummaryModel, userProfileDto, BulkUploadStatus.REJECTING.name());

            loanInterestUploadModels.forEach(item
                    -> updateLoanInterestUpdateRequest(item,
                    "", userProfileDto));

            loanInterestUploadRepository.saveAllAndFlush(loanInterestUploadModels);

            asyncLoanUpdateService.processBatchRejection(bulkLoanSummaryModel, loanInterestUploadModels, userProfileDto, auditMetaInfoDto, httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Rejection in progress!");

        } catch (Exception ex) {

            log.info(
                    "LoanUpdateService | rejectBatch : Interest rate change review failed | error message : {}",
                    ex.getMessage(), ex);
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Approved interest rate modification", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        "", "",
                        "", "",
                        "", httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanUpdateService | rejectBatch : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw new BadRequestException("Could not reject batch. Please try again.");
        }
    }


    private void updateBatchStatus(BulkLoanSummaryModel summary,
                                   UserProfileDto userProfile,
                                   String batchStatus) {
        String reviewerFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        summary.setStatus(batchStatus);
        summary.setLastModifiedBy(reviewerFullName);
        summary.setLastModifiedById(userProfile.getId());
        summary.setLastModifiedDate(getCurrentTimestamp());
        bulkLoanSummaryRepository.save(summary);
    }


    public ResponseBodyWrapperDto<Page<LoanInterestUploadModel>> getFailureReport(String batchId,
                                                                                  int page, int size,
                                                                                  String sortBy, String sortOrder) {
        try {

            PageRequest pageRequest = PageRequest
                    .of(page, size, Sort.Direction.fromString(sortOrder), sortBy);

            Page<LoanInterestUploadModel> validRows =
                    loanInterestUploadRepository
                            .findAllByBatchIdAndRequestStatusAndProcessedTrueAndIsDeletedFalse(
                                    batchId, LoanStatus.FAILED, pageRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), validRows);
        } catch (Exception e) {
            log.error("Exception in getFailureReport: ", e);
            throw new BadRequestException("Could not get failure reports. Please try again.");
        }
    }

}
