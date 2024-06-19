package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.opening.AccountOpeningClient;
import com.bazaratech.seabaas.client.account.opening.AccountOpeningRequestDto;
import com.bazaratech.seabaas.client.account.opening.AccountOpeningResponseDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.configs.PropConfigs;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.LoanRepaymentDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.LoanCheckerRequestDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDraftDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperLoanRoutingDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.LoanSuggestionDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFetchType;
import com.bazaratech.seabaas.enums.LoanRequestType;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.extractBranchCode;
import static com.bazaratech.seabaas.util.CommonUtil.formulateAccountOpeningRequest;
import static com.bazaratech.seabaas.util.CommonUtil.generateUniqueLoanAccountNumber;
import static com.bazaratech.seabaas.util.CommonUtil.getLoanResponseBodyDto;
import static com.bazaratech.seabaas.util.CommonUtil.logLoanActivities;
import static com.bazaratech.seabaas.util.CommonUtil.populateDisbursementTranches;
import static com.bazaratech.seabaas.util.CommonUtil.updateGateKeeperFields;

@Service
@Slf4j
public class LoanService {
    public static HashMap<String, String> tokenMap = new HashMap<>();
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepository loanRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final ModelMapper modelMapper;
    private final DisbursementMethodService disbursementMethodService;
    private final RetrieveProductDetails retrieveProductDetails;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanAssetRepository loanAssetRepository;
    private final AuditLogPublisherService auditLogPublisherService;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AccountOpeningClient accountOpeningClient;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository repaymentScheduleRepository;
    private final InAppNotificationService inAppNotificationService;
    private final EmailNotificationService emailNotificationService;

    LocalDateTime startTime = LocalDateTime.now();
    ProductResponseDto product = new ProductResponseDto();
    LoanActivityModel loanActivityModel = new LoanActivityModel();
    ObjectMapper mapper = new ObjectMapper();
    private final PropConfigs propConfigs;
    Map<String, String> loanMap = new HashMap<>();

    @Autowired
    public LoanService(LoanRepository loanRepository, LoanRequestRepository loanRequestRepository,
                       LoanActivityRepository loanActivityRepository, LoanRepaymentScheduleRepository repaymentScheduleRepository,
                       ModelMapper modelMapper, DisbursementMethodService disbursementMethodService,
                       InAppNotificationService inAppNotificationService, EmailNotificationService emailNotificationService,
                       RetrieveProductDetails retrieveProductDetails, LoanDisbursementService loanDisbursementProcessor,
                       LoanAssetRepository loanAssetRepository, AuditLogPublisherService auditLogPublisherService, SystemsAuditUtil systemsAuditUtil, AccountOpeningClient accountOpeningClient, LoanRepaymentScheduleService loanRepaymentScheduleService, PropConfigs propConfigs) {
        this.loanRepository = loanRepository;
        this.loanActivityRepository = loanActivityRepository;
        this.modelMapper = modelMapper;
        this.disbursementMethodService = disbursementMethodService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.loanDisbursementService = loanDisbursementProcessor;
        this.loanAssetRepository = loanAssetRepository;
        this.auditLogPublisherService = auditLogPublisherService;
        this.systemsAuditUtil = systemsAuditUtil;
        this.accountOpeningClient = accountOpeningClient;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.propConfigs = propConfigs;
        this.loanRequestRepository = loanRequestRepository;
        this.repaymentScheduleRepository = repaymentScheduleRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.emailNotificationService = emailNotificationService;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoan(RequestBodyWrapperDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        mapper.registerModule(new JavaTimeModule());
        //UserProfileDto userProfile;
        tokenMap.put("ACCESS_TOKEN", token);
        //retrieving the product to validate all the product related checks before creating the loan
        try {
            product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
            //userProfile = getUserDetails(retrieveUserDetailsService, token);
        } catch (Exception e) {
            try {
                startTime = LocalDateTime.now();
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                        "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
            } catch (JsonProcessingException ex) {
                log.info("LoanService | createLoan | Exception: {}", ex.getLocalizedMessage());
            }
            log.info("LoanService | createLoan | Exception: ", e);
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
        }

        if (disbursementMethodService.isDisbursementDateRequired(request.getLoan().getDisburseMethod()) &&
                (request.getLoan().getDisburseDate()).compareTo(new Timestamp(System.currentTimeMillis())) < 0) {
            log.info("LoanService | createLoan | Error: {} cannot be scheduled in the past!", request.getLoan().getDisburseMethod());
            throw new BadRequestException(request.getLoan().getDisburseMethod() + " cannot be scheduled in the past. Revise the disbursement dates and try again!");
        }

        //check if the loan amount is within the product minimum and maximum loan principal
        if (isPrincipalAmountWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
            //check if the loan tenor is within the product minimum and maximum loan tenor
            if (isLoanTenorWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
                LoanRequestModel loanRequestModel = modelMapper.map(request.getLoan(), LoanRequestModel.class);
                loanRequestModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(request.getLoan().getTenorPeriod())));
                loanRequestModel.setSuperUser(userProfile.getIs_superuser());
                loanRequestModel.setLoanAccount(null);
                loanRequestModel.setIsLoanDraft(false);
                loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
                loanRequestModel.setIsLoanRequest(false);
                loanRequestModel.setIsLoanRecord(false);
                loanRequestModel.setProductName(product.getResponseData().getName());
                loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
                loanRequestModel.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                loanRequestModel.setTranchedDisbursementEnabled(false);
                loanRequestModel.setTranches(null);
                loanRequestModel.setLoanId(null);

                loanRequestModel.setApplicationStage(LoanActivityState.INITIATED);
                loanRequestModel.setDisbursementAccountSource(request.getLoan().getDisbursementAccountSource());
                updateGateKeeperFields(userProfile, loanRequestModel);

                // validate turnover and earnings requirement for loan booking
                //TODO: We are disabling earning and turnover functionality for the time being
                 /* if (product.getResponseData().getProductEligibilityCriteria().isRequireEarning()) {
                    ProductEligibilityCriteriaDto eligibilityCriteriaDto = product.getResponseData().getProductEligibilityCriteria();
                    double expectedEarnedAmount = 0.00;
                    double actualEarnedAmount = 0.00;
                    String earningType = eligibilityCriteriaDto.getEarnType();
                    Integer earnPeriodValue = eligibilityCriteriaDto.getEarnPeriodValue();
                    String earnPeriod = eligibilityCriteriaDto.getEarnPeriod();
                    BigDecimal earnValue = eligibilityCriteriaDto.getEarnValue();
                    String startDate = null;
                    String endDate = LocalDate.now().toString();
                    startDate = getStartDate(earnPeriodValue, earnPeriod);

                    if ((earningType.equalsIgnoreCase(FIXED_EARNING_TYPE))) {
                        expectedEarnedAmount = earnValue.doubleValue();
                    } else if (earningType.equalsIgnoreCase(PERCENT_EARNING_TYPE)) {
                        expectedEarnedAmount = (earnValue.doubleValue() / 100) * loanDisbursementService.getNewPrincipleAfterEquityDeduction(loanRequestModel);
                    }

                    TransactionResponseBodyDto responseBodyDto = accountTransactionsRetriever.fetchAllTransactionsByAccountIdAndTransactionType(
                            startDate, endDate, loanRequestModel.getDisburseAcct(), "CR");

                    actualEarnedAmount = responseBodyDto.getTransactions().stream()
                            .filter(transaction -> transaction.getTransactionStatus().equalsIgnoreCase("successful"))
                            .mapToDouble(transaction -> transaction.getTransactionAmount().doubleValue())
                            .sum();

                    if (actualEarnedAmount < expectedEarnedAmount) {
                        throw new InsufficientFundsException(
                                String.format("Insufficient TurnOver. Earnings/TurnOver for account number: " +
                                        "%s  for the period: %s to %s is %s.%s which is less than required Turnover by: %s", loanRequestModel.getDisburseAcct(), endDate, startDate, loanRequestModel.getCurrency(), actualEarnedAmount, (expectedEarnedAmount - actualEarnedAmount)));
                    }

                    loanRequestModel.setEarningDuration(earnPeriodValue);
                    loanRequestModel.setTurnOverEarnPeriod(earnPeriod);
                    loanRequestModel.setEarningType(earningType);
                    loanRequestModel.setEarnValue(earnValue);
                }
                 */

                //validate disbursement details
                boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(request.getLoan().getDisburseMethod());

                if ((request.getLoan().getDisburseDate() == null || request.getLoan().getDisburseDate().toString().isEmpty()) && disbursementStatus) {
                    log.info("LoanService | createLoan | Disbursement option selected requires disbursement date which is not provided!");
                    throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                }

                if (!product.getResponseData().getCurrency().equalsIgnoreCase(request.getLoan().getCurrency())) {
                    log.info("LoanService | createLoan | The currency of the selected product does not match the provided currency.");
                    throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                }
                if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0)
                    loanRequestModel.setMoratoriumValue(1);

                loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
                LoanRequestModel loanRequest;
                try {
                    loanRequest = loanRequestRepository.save(loanRequestModel);

                    if (request.getCollateral() != null && !request.getCollateral().isEmpty()) {
                        associateCollateralsWithLoan(request, loanRequest.getLoanId());
                    }
                } catch (Exception e) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                            "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
                    log.info("LoanService | createLoan | Exception: ", e);
                    throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
                }
                LoanResponseBodyDto loanRequestResponse = getLoanResponseBodyDto(loanRequest);
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                        "", "", loanRequest.getRequestId().toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());

                // Generate & persist in-app notification event and send email notifications to reviewers/approvers
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.NEW_LOAN_REQUEST_EVENT, userProfile,
                        token, false, loanRequest.getRequestId());
                emailNotificationService.sendNewLoanRequestsEmailNotification(loanRequest, token);
                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanRequestResponse);
            } else {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                        "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
                log.error("LoanService | createLoan | Loan tenor is outside the range of the product minimum and the product maximum");
                throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
            }
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
            log.error("LoanService | createLoan | Loan amount is outside the range of the product minimum and the product maximum");
            throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
        }
    }

    private void associateCollateralsWithLoan(RequestBodyWrapperDto request, UUID loanId) {

        request.getCollateral().forEach(collateralId -> loanAssetRepository.findById(collateralId)
                .ifPresent(asset -> {
                    asset.setRequestId(loanId);
                    loanAssetRepository.save(asset);
                }));
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanReview(UUID loanId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        LoanRequestModel loanRequestModel = loanRequestRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("No loan request with loan id: " + loanId + " found"));
        LoanRequestModel original = loanRequestModel;
        LoanResponseBodyDto loanResponse;
         startTime = LocalDateTime.now();
        StringBuilder changedFields = new StringBuilder();

        updateLoanRequestForReview(loanRequestModel, userProfile);

        if (loanRequestModel.getSuperUser()) {
            LoanCheckerRequestDto checkerRequestDto = createCheckerRequestDto();

            logLoanActivities(loanId, "INITIATED", "Individual loan request booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

            AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
            loanResponse = initiateDisbursementAndApproval(loanRequestModel, userProfile, checkerRequestDto, httpServletRequest, token, auditMetaInfoDto);
            try {
                populateAuditLog(systemsAuditUtil, auditLogPublisherService, token, userProfile, httpServletRequest, loanResponse, original, startTime, changedFields,
                        auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), loanId.toString(), loanRequestModel.getPrincipal().toString(), loanRequestModel.getProductId().toString());
            } catch (JsonProcessingException e) {
                log.error("Error while populating audit log: {}", e.getMessage());
            }

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
        }

        LoanRequestModel result = loanRequestRepository.save(loanRequestModel);
        loanResponse = getLoanResponseBodyDto(result);

        try {
            populateAuditLog(systemsAuditUtil, auditLogPublisherService, token, userProfile, httpServletRequest, result, original, startTime, changedFields,
                    "", "", loanId.toString(), loanRequestModel.getPrincipal().toString(), loanRequestModel.getProductId().toString());
        } catch (JsonProcessingException e) {
            log.error("Error while populating audit log: {}", e.getMessage());
        }
        logLoanActivities(loanId, "INITIATED", "Individual loan booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW",loanActivityRepository);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoan(UUID loanId, RequestBodyWrapperDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        tokenMap.put("ACCESS_TOKEN", token);
        LoanDto updatedLoan = request.getLoan();
        ProductResponseDto product = retrieveProductDetails.retrieveProductDetails(updatedLoan.getProductId());

        LoanResponseBodyDto loanResponse;
        LoanDto originalLoanDto;
        Optional<LoanRequestModel> existingLoanRequestOptional = loanRequestRepository.findById(loanId);
        Optional<LoanModel> existingLoanOptional = loanRepository.findById(loanId);

        if (existingLoanOptional.isEmpty() && existingLoanRequestOptional.isEmpty()) {
            log.error("CorporateLoanService | updateLoan | Loan with Loan Id: {} not found", loanId);
            throw new NotFoundException("Loan with Loan Id: " + loanId + " not found");

        }
        LoanRequestModel existingLoanRequest = new LoanRequestModel();
        LoanModel existingLoan = null;
        if (existingLoanRequestOptional.isPresent()){
            existingLoanRequest = existingLoanRequestOptional.get();
            // Copy non-null properties from updatedLoan to existingLoan
            BeanUtils.copyProperties(updatedLoan, existingLoanRequest, getNullPropertyNames(updatedLoan));
            // Capture the current state of the existing loan before updates
            originalLoanDto = convertToLoanDto(existingLoanRequest);
        } else {
            existingLoan = existingLoanOptional.get();
            // Copy non-null properties from updatedLoan to existingLoan
            BeanUtils.copyProperties(updatedLoan, existingLoan, getNullPropertyNames(updatedLoan));
            // Capture the current state of the existing loan before updates
            originalLoanDto = convertToLoanDto(existingLoan);
        }

        if (updatedLoan.getPrincipal() != null && isPrincipalAmountWithinProductMinAndMax(updatedLoan, product.getResponseData())) {
            if (isLoanTenorWithinProductMinAndMax(updatedLoan, product.getResponseData())) {
                boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(updatedLoan.getDisburseMethod());

                if ((updatedLoan.getDisburseDate() == null || request.getLoan().getDisburseDate().toString().isEmpty()) && disbursementStatus) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
                    log.error("LoanService | updateLoan | Disbursement option selected requires disbursement date which is not provided!");
                    throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                }

                if (!product.getResponseData().getCurrency().equalsIgnoreCase(request.getLoan().getCurrency())) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
                    log.error("LoanService | updateLoan | The currency of the selected product does not match the provided currency.");
                    throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                }
                if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
                    log.error("LoanService | updateLoan | The moratorium value must be greater than 0.");
                    throw new BadRequestException("The moratorium value must be greater than 0.");
                }

                if (existingLoanRequestOptional.isPresent()) {
                    if(!existingLoanRequest.getApplicationStage().equals(LoanActivityState.APPROVED)) {
                        existingLoanRequest.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                        existingLoanRequest.setLastModifiedById(userProfile.getId());
                        existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
                        existingLoanRequest.setLoanAccount(null);
                        existingLoanRequest.setIsLoanDraft(false);
                        existingLoanRequest.setProductName(product.getResponseData().getName());
                        existingLoanRequest.setLoanTypeId(product.getResponseData().getProductTypeId());
                        existingLoanRequest.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                        existingLoanRequest.setApplicationStage(LoanActivityState.IN_REVIEW);
                    }
                    loanMap = getChangedFields(originalLoanDto, updatedLoan);
                    if (!loanMap.isEmpty()) {
                        existingLoanRequest.setChangedColumns(loanMap.toString());
                        log.info("LoanService | updateLoan | Changed fields: {}", loanMap);
                    }
                    loanResponse = getLoanResponseBodyDto(loanRequestRepository.save(existingLoanRequest));
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan-request", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());

                    logLoanActivities(loanId, "MODIFIED", "Individual Loan Request booking updated by " + userProfile.getFirstname(), userProfile, "REVIEW",loanActivityRepository);
                } else {
                    if (!existingLoan.getApplicationStage().equals(LoanActivityState.APPROVED)) {
                        existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                        existingLoan.setLastModifiedById(userProfile.getId());
                        existingLoan.setLastModifiedDate(getCurrentTimestamp());
                        existingLoan.setLoanAccount(null);
                        existingLoan.setIsLoanDraft(false);
                        existingLoan.setProductName(product.getResponseData().getName());
                        existingLoan.setLoanTypeId(product.getResponseData().getProductTypeId());
                        existingLoan.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                        existingLoan.setApplicationStage(LoanActivityState.IN_REVIEW);
                    }
                    // Log changed fields
                    loanMap = getChangedFields(originalLoanDto, updatedLoan);
                    if (!loanMap.isEmpty()) {
                        existingLoan.setChangedColumns(loanMap.toString());
                        log.info("LoanService | updateLoan | Changed fields: {}", loanMap);
                    }
                    loanResponse = getLoanResponseBodyDto(loanRepository.save(existingLoan));
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
                    logLoanActivities(loanId, "MODIFIED", "Individual Loan updated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
                }
                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

            } else {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                        "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
                log.error("LoanService | updateLoan | Loan Request tenor is outside the range of the product minimum and the product maximum.");
                throw new BadRequestException("Loan Request tenor is outside the range of the product minimum and the product maximum");
            }
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                    "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
            log.error("LoanService | updateLoan | Loan Request amount is outside the range of the product minimum and the product maximum.");
            throw new BadRequestException("Loan Request amount is outside the range of the product minimum and the product maximum");
        }
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> confirmLoanAction(LoanCheckerRequestDto request,
                                                                         HttpServletRequest httpServletRequest, final String accessToken, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        LoanRequestModel existingLoanRequest = loanRequestRepository.findByRequestIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(request.getRequestId(), LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, true)
                .orElseThrow(() -> new NotFoundException("Loan request with Application State[IN_REVIEW] and request Id:" + request.getRequestId() + " not found"));

        if (!existingLoanRequest.getLoanRequestType().equals(LoanRequestType.BOOKING)) {
            throw new BadRequestException("Loan Request Type is not Booking");
        }

        String branchCode = "HQ";
        if (userProfile != null && userProfile.getBranch_code() != null){
            branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        assert userProfile != null;
        existingLoanRequest.setReviewedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
        existingLoanRequest.setReviewedById(userProfile.getId());
        existingLoanRequest.setReviewedDate(getCurrentTimestamp());
        existingLoanRequest.setReviewer(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        existingLoanRequest.setReviewerBranch(branchCode);

        if (request.getApprovalStatus().equals(LoanActivityState.IN_ISSUE)) {
            existingLoanRequest.setApplicationStage(LoanActivityState.IN_ISSUE);
            existingLoanRequest.setStatus(LoanStatus.CLOSED_REJECTED);
            existingLoanRequest.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
            existingLoanRequest.setLastModifiedById(userProfile.getId());
            existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
            LoanRequestModel updatedLoanRequest = loanRequestRepository.save(existingLoanRequest);

            // Generate & persist in-app notification event and send email notifications to borrower and initiator
            inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT, userProfile,
                    accessToken, false, existingLoanRequest.getRequestId());
            emailNotificationService.sendEmailNotificationOnLoanRejectionAction(existingLoanRequest, accessToken, httpServletRequest, userProfile);


            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,accessToken,userProfile,httpServletRequest, mapper.writeValueAsString(request),mapper.writeValueAsString(existingLoanRequest),startTime,"Rejection of a request", loanMap.toString(),
                    "", "", updatedLoanRequest.getLoanId() != null ? updatedLoanRequest.getLoanId().toString() : updatedLoanRequest.getRequestId().toString(), updatedLoanRequest.getPrincipal().toString(), updatedLoanRequest.getProductId().toString());
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), getLoanResponseBodyDto(updatedLoanRequest));
        }

        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        LoanResponseBodyDto loanResponse = initiateDisbursementAndApproval(existingLoanRequest, userProfile, request, httpServletRequest, accessToken, auditMetaInfoDto);


        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,accessToken,userProfile,httpServletRequest, mapper.writeValueAsString(loanResponse.getLoan()),mapper.writeValueAsString(existingLoanRequest),startTime,"Approval of a request", loanMap.toString(),
                auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), loanResponse.getLoanId() != null ? loanResponse.getLoanId().toString() : loanResponse.getRequestId().toString(), loanResponse.getLoan().getPrincipal().toString(), loanResponse.getLoan().getProductId().toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

    }

    public LoanResponseBodyDto initiateDisbursementAndApproval(LoanRequestModel existingLoanRequest, UserProfileDto userProfile,
                                                               LoanCheckerRequestDto request, HttpServletRequest httpServletRequest,
                                                               String accessToken, AuditMetaInfoDto auditMetaInfoDto) {
        mapper.registerModule(new JavaTimeModule());
        UUID loanId = existingLoanRequest.getRequestId();
        LoanResponseBodyDto loanResponse;
        LoanRequestModel updatedLoanRequest;
        UUID requestId = existingLoanRequest.getRequestId();
        Collection<LoanDisbursementModel> disbursements;
        // check if loan disbursement is set to disbursed on SCHEDULED_DISBURSEMENT_DATE or upon approval
        try {
            if (disbursementMethodService.isDisbursementDateRequired(existingLoanRequest.getDisburseMethod()) &&
                    (existingLoanRequest.getDisburseDate()).compareTo(Timestamp.valueOf(LocalDateTime.now())) > 0) {
                existingLoanRequest.setDisburseDate(Timestamp.valueOf(existingLoanRequest.getDisburseDate().toString()));
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, accessToken);

                disbursements = populateDisbursementTranches(updatedLoanRequest, existingLoanRequest.getTranches(), userProfile);
                updatedLoanRequest.setDisbursements(disbursements);
                loanRequestRepository.save(updatedLoanRequest);

                loanResponse = getLoanResponseBodyDto(updatedLoanRequest);

                // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                LoanModel loan = new LoanModel();
                BeanUtils.copyProperties(updatedLoanRequest, loan);
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_EVENT, userProfile
                        , accessToken, true, loan.getLoanId());
                emailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction(loan, accessToken);
                logLoanActivities(requestId, "APPROVED", "Individual loan booking reviewed by " + userProfile.getFirstname(), userProfile, "DISBURSEMENT",loanActivityRepository);

            } else if (existingLoanRequest.getDisburseMethod().equals(DisbursementMethodEnum.NO_DISBURSEMENT)) {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, accessToken);
                createLoanRecordWithoutDisbursement(updatedLoanRequest, accessToken, httpServletRequest,  userProfile);
                loanRequestRepository.save(updatedLoanRequest);
                loanResponse = getLoanResponseBodyDto(updatedLoanRequest);

                logLoanActivities(requestId, "APPROVED", "Individual loan " + updatedLoanRequest.getLoanRequestType().toString() + " reviewed by " + userProfile.getFirstname(), userProfile, "DISBURSEMENT",loanActivityRepository);
            } else {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, accessToken);

                disbursements = populateDisbursementTranches(updatedLoanRequest, existingLoanRequest.getTranches(), userProfile);
                disbursements.forEach((disbursement) -> disbursement.setScheduledDisbursementDate(LocalDateTime.now()));
                updatedLoanRequest.setDisbursements(disbursements);
                loanRequestRepository.save(updatedLoanRequest);

                // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                LoanModel loan = new LoanModel();
                BeanUtils.copyProperties(updatedLoanRequest, loan);
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_EVENT, userProfile,
                        accessToken, true, loan.getLoanId());
                emailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction(loan, accessToken);

                if (request.getApprovalStatus().equals(LoanActivityState.APPROVED))
                    loanDisbursementService.disburseLoanToCustomer(updatedLoanRequest, accessToken, loanMap, httpServletRequest, auditMetaInfoDto);

                loanResponse = getLoanResponseBodyDto(updatedLoanRequest);

                loanResponse.setLoanMaturityDate(Timestamp.valueOf(loanMap.get("MaturityDate")));
                logLoanActivities(requestId, "DISBURSED", "Individual loan approved and disbursed by " + userProfile.getFirstname(), userProfile, "PERFORMING",loanActivityRepository);
            }

            return loanResponse;
        } catch (Exception exception) {
            log.error("Exception occurred while approving loan request id: {} ", requestId);
            LoanRequestModel loanRequestModel = loanRequestRepository.findById(requestId).get();
            loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
            loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanRequestRepository.save(loanRequestModel);

            throw new InternalErrorException("An error occurred: "+ exception.getLocalizedMessage());

        }
    }

    private void createLoanRecordWithoutDisbursement(LoanRequestModel loanRequest, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        LoanModel loanModel = new LoanModel();
        BeanUtils.copyProperties(loanRequest, loanModel);
        loanModel.setStatus(LoanStatus.DISBURSED);
        loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        loanModel.setApplicationStage(LoanActivityState.PERFORMING);
        loanModel.setIsLoanRecord(true);
        LoanModel createdLoan = loanRepository.save(loanModel);
        generateRepaymentSchedule(createdLoan.getLoanId(), token, httpServletRequest,userProfile);

        loanRequest.setLoanId(loanModel.getLoanId());
        loanRequest.setLoanMaturityDate(loanModel.getLoanMaturityDate());
    }

    @Async
    protected void generateRepaymentSchedule(UUID loanId, String accessToken, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, accessToken,httpServletRequest,userProfile, false);
    }

    private LoanRequestModel changeLoanObjectStatusToApproved(LoanActivityState loanActivityState, String comment, UserProfileDto user, LoanRequestModel existingLoanRequest, String accessToken) {
        mapper.registerModule(new JavaTimeModule());
        String branchCode = "HQ";
        if (user.getBranch_code() != null && !user.getBranch_code().isEmpty()){
            branchCode = extractBranchCode(user.getBranch_code().get(0));
        }

        String userFullname = String.format("%s %s",user.getFirstname(), user.getLastname());

        existingLoanRequest.setStatus(LoanStatus.CLOSED_REJECTED);
        existingLoanRequest.setLastModifiedBy(userFullname);
        existingLoanRequest.setLastModifiedById(user.getId());
        existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
        existingLoanRequest.setApplicationStage(loanActivityState);

        if (loanActivityState.equals(LoanActivityState.APPROVED)) {

            String loanAccountNumber = generateUniqueLoanAccountNumber(existingLoanRequest, loanRequestRepository);

            existingLoanRequest.setLoanAccount(loanAccountNumber);
            existingLoanRequest.setStatus(LoanStatus.APPROVED);
            existingLoanRequest.setReviewedBy(userFullname);
            existingLoanRequest.setReviewedById(user.getId());
            existingLoanRequest.setReviewedDate(getCurrentTimestamp());
            existingLoanRequest.setReviewerBranch(branchCode);
            existingLoanRequest.setReviewerComment(comment);

            //create internal account
            AccountOpeningRequestDto accountOpeningRequestDto = formulateAccountOpeningRequest(existingLoanRequest, propConfigs);
            try {
                log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Request: {}", mapper.writeValueAsString(accountOpeningRequestDto));
                AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(accountOpeningRequestDto, accessToken).getBody();
                log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Request: {}", mapper.writeValueAsString(accountOpeningRequestDto));

                log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Response: {}", mapper.writeValueAsString(accountOpeningResponse));
            }catch (Exception exception){
                log.error("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Exception: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred: "+exception.getLocalizedMessage());
            }
        }

        return existingLoanRequest;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> deleteLoan(UUID loanId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        LoanRequestModel existingLoan = loanRequestRepository.findByRequestIdAndRequestStatus(loanId,RequestStatusEnum.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Loan Request with loan id: " + loanId + " not found"));
        //assert existingLoanOptional.isPresent();
        //LoanModel existingLoan = existingLoanOptional.get();
        LoanRequestModel originalLoan = existingLoan;
        if (existingLoan.getCreatedById().equals(userProfile.getId())) {
            existingLoan.setRequestStatus(RequestStatusEnum.INACTIVE);
            existingLoan.setDeleteBy(userProfile.getUsername());
            existingLoan.setDeletedById(userProfile.getId());
            existingLoan.setDeletedDate(getCurrentTimestamp());
            existingLoan.setApplicationStage(LoanActivityState.DELETED);
            existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            existingLoan.setLastModifiedById(userProfile.getId());
            existingLoan.setLastModifiedDate(getCurrentTimestamp());
            existingLoan.setIsLoanRequest(false);
            existingLoan.setIsLoanRecord(false);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "",mapper.writeValueAsString(originalLoan),startTime,"delete-loan", loanMap.toString(),
                    "", "", loanId.toString(), existingLoan.getPrincipal().toString(), existingLoan.getProductId().toString());
            logLoanActivities(loanId, "DELETED", "Individual loan booking deleted by " + userProfile.getFirstname(), userProfile, "",loanActivityRepository);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), null);
        }else{
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "",mapper.writeValueAsString(originalLoan),startTime,"delete-loan", loanMap.toString(),
                    "", "", loanId.toString(), existingLoan.getPrincipal().toString(), existingLoan.getProductId().toString());
            throw new BadRequestException("Deletion denied! You cannot delete a loan that you did not initiate.");
        }

    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrieveLoanByLoanId(UUID loanId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

        LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(existingLoan);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                "", "", loanId.toString(), existingLoan.getPrincipal().toString(), existingLoan.getProductId().toString());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrieveLoanRequestByRequestId(UUID requestId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        LoanRequestModel loanRequestModel = loanRequestRepository.findByRequestId(requestId).orElseThrow(
                () -> new NotFoundException("request with request id: " + requestId + " not found"));

        LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(loanRequestModel);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                "", "", requestId.toString(), loanRequestModel.getPrincipal().toString(), loanRequestModel.getProductId().toString());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }


    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> retrieveLoanByProductId(UUID productId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        List<LoanResponseBodyDto> existingLoan = loanRepository.findByProductIdAndRequestStatusOrderByDateCreatedDesc(productId, RequestStatusEnum.ACTIVE)
                .stream().map(model -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                            "", "", model.getLoanId().toString(), model.getPrincipal().toString(), model.getProductId().toString());

                    return loanResponse;
                }).toList();


        if (existingLoan.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                    "", "", "", "", productId.toString());
            throw new NotFoundException("Loan with product id: " + productId + " not found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoan);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoanDraft(RequestBodyWrapperDraftDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        LoanRequestModel draftLoan = toDraftEntity(request.getLoan());
        if (request.getLoan() != null && request.getLoan().getProductId() != null) {
            product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
            draftLoan.setProductName(product.getResponseData().getName());
        }
        draftLoan.setApplicationStage(LoanActivityState.DRAFT);

        updateGateKeeperFields(userProfile, draftLoan);

        draftLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
        draftLoan.setIsLoanDraft(true);
        draftLoan.setIsLoanRequest(true);
        draftLoan.setLoanTypeName(LoanTypesEnum.INDIVIDUAL.name());

        LoanResponseBodyDto loanRequestResponse;
        try {
            draftLoan.setLoanAccount(null);

            LoanRequestModel draft = loanRequestRepository.save(draftLoan);
            loanRequestResponse = getLoanResponseBodyDto(draft);

            logLoanActivities(draft.getRequestId(), "INITIATED", "Individual loan draft initiated  by " + userProfile.getFirstname(), userProfile, "UPDATE",loanActivityRepository);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),"",startTime,"New Booking-draft", loanMap.toString(),
                    "", "", draft.getRequestId().toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),"",startTime,"New Booking-draft", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator. Error: " + e.getMessage());
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanRequestResponse);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoanDraft(UUID loanId, RequestBodyWrapperDraftDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        Optional<LoanRequestModel> existingLoanOptional = loanRequestRepository.findByRequestIdAndRequestStatus(loanId, RequestStatusEnum.ACTIVE);
        if (existingLoanOptional.isEmpty())
            throw new NotFoundException("Loan with Loan Id:" + loanId + " not found");

        LoanRequestModel existingLoan = existingLoanOptional.get();
        LoanRequestModel originalRecord = existingLoan;

        LoanDto updatedLoanDto = mapper.convertValue(request.getLoan(),LoanDto.class);

        // Capture the current state of the existing loan before updates
        LoanDto originalLoanDto = convertToLoanDto(existingLoan);

        LoanDraftDto updatedLoanDraft = request.getLoan();
        if (request.getLoan() != null && request.getLoan().getProductId() != null) {
            ProductResponseDto product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
            existingLoan.setProductName(product.getResponseData().getName());
        }
        // Copy non-null properties from updatedLoan to existingLoan
        assert updatedLoanDraft != null;
        BeanUtils.copyProperties(updatedLoanDraft, existingLoan, getNullPropertyNames(updatedLoanDraft));

        existingLoan.setApplicationStage(LoanActivityState.DRAFT);
        existingLoan.setLoanTypeName(LoanTypesEnum.INDIVIDUAL.name());

        existingLoan.setLastModifiedDate(getCurrentTimestamp());
        existingLoan.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
        existingLoan.setLastModifiedById(userProfile.getId());

        existingLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
        existingLoan.setIsLoanDraft(true);
        existingLoan.setIsLoanRequest(true);

        LoanResponseBodyDto loanResponse;
        try {
            existingLoan.setLoanAccount(null);

            // Log changed fields
            loanMap = getChangedFields(originalLoanDto, updatedLoanDto);
            if (!loanMap.isEmpty()) {
                existingLoan.setChangedColumns(loanMap.toString());
                log.info("LoanService | updateLoan | Changed fields: {}", loanMap);
            }
            LoanRequestModel draft = loanRequestRepository.save(existingLoan);
            loanResponse = getLoanResponseBodyDto(draft);

            logLoanActivities(draft.getRequestId(), "MODIFIED", "Individual loan draft updated by " + userProfile.getFirstname(), userProfile,"REVIEW", loanActivityRepository);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),mapper.writeValueAsString(originalRecord),startTime,"update-loan-draft", loanMap.toString(),
                    "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());

        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "",mapper.writeValueAsString(originalRecord),startTime,"update-loan-draft", loanMap.toString(),
                    "", "", existingLoan.getLoanId().toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString());
            log.info("LoanService | updateLoanDraft | Exception: " + e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Please contact the system administrator: " + e.getLocalizedMessage());
        }


        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> fetchAllLoanDrafts(String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        List<LoanResponseBodyDto> existingLoanDraft = loanRepository.findByIsLoanDraftAndRequestStatus(true, RequestStatusEnum.ACTIVE).stream()
                .map(loanDraft -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(loanDraft);
                    try {
                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "",mapper.writeValueAsString(loanDraft),startTime,"View-drafts", loanMap.toString(),
                                "", "", loanDraft.getLoanId().toString(), loanDraft.getPrincipal().toString(), loanDraft.getProductId().toString());
                    } catch (JsonProcessingException e) {
                        log.error("LoanService | fetchAllLoanDrafts | Exception: {}", e.getLocalizedMessage());
                    }

                    return loanResponse;
                }).collect(Collectors.toList());
        if (existingLoanDraft.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View-drafts", loanMap.toString(),
                    "", "", "", "", "");
            throw new NotFoundException("No loan draft found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoanDraft);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> filterLoans(UUID loanId, String token, UUID product, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        List<LoanResponseBodyDto> loanList = loanRepository.findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(product, loanId, RequestStatusEnum.ACTIVE)
                .stream()
                .map(CommonUtil::getLoanResponseBodyDto)
                .toList();
        if (loanList.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                    "", "", loanId.toString(), "", "");
            throw new NotFoundException("There are no loans for the productId or loanId provided");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                "", "", loanId.toString(), "", "");
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanList);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoans(Pageable pageable, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        Page<LoanResponseBodyDto> loanBody = loanRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                .map(CommonUtil::getLoanResponseBodyDto);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                "", "", "", "", "");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> findLoanDraftByUserId(UUID userId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        List<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(userId, LoanActivityState.DRAFT, RequestStatusEnum.ACTIVE)
                .stream().map(CommonUtil::getLoanResponseBodyDto).toList();
        if (loans.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                    "", "", "", "", "");
            throw new NotFoundException("No loan drafts for user: " + userId + " found");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                "", "", "", "", "");
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> listAllPendingLoans(Pageable pageable, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        Page<LoanResponseBodyDto> loans = loanRepository.findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, pageable)
                .map(CommonUtil::getLoanResponseBodyDto);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                "", "", "", "", "");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> filterByLoanStatus(LoanActivityState loanStatus, Pageable pageable, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        Page<LoanResponseBodyDto> loanBody = loanRepository.findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(loanStatus, RequestStatusEnum.ACTIVE, true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);

                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                            "", "", "", "", "");

                    return loanResponse;
                });
        if (loanBody.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                    "", "", "", "", "");

            throw new NotFoundException("No loan record(s) with status: " + loanStatus + " found");
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanActivityState>> fetchAllLoanStatuses(String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), Arrays.asList(LoanActivityState.values()));
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchActiveLoansTiedToAnAccountNumber(String accountNumber, Pageable pageable,
                                                                                                   HttpServletRequest httpServletRequest, String token, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        //Fetch Active loans tied to a customer account number
        List<LoanStatus> loanStatuses = List.of(LoanStatus.APPROVED, LoanStatus.DISBURSED);
        List<LoanActivityState> loanActivityStates = List.of(LoanActivityState.APPROVED, LoanActivityState.NON_PERFORMING, LoanActivityState.PERFORMING);

        Page<LoanModel> loanModels = loanRepository.findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(accountNumber,
                loanStatuses, RequestStatusEnum.ACTIVE, loanActivityStates, pageable);

        Page<LoanResponseBodyDto> loanDtoPage = loanModels.map(model -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(CommonUtil.convertModelToDto(model));
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                    "", "", model.getLoanId().toString(), model.getPrincipal().toString(), model.getProductId().toString());

            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> fetchLoansTiedToALoanAccountNumber(String loanAccountNumber, HttpServletRequest httpServletRequest,
                                                                                                String token, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        //Fetch  loans tied to a loan account number

        LoanModel loanModel= loanRepository.findByLoanAccount(loanAccountNumber)
                .orElseThrow(() -> new NotFoundException("No loan record with loan account number: " + loanAccountNumber + " found"));

        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
        loanResponse.setLoan(CommonUtil.convertModelToDto(loanModel));
        loanResponse.setLoanAccount(loanModel.getLoanAccount());
        loanResponse.setLoanId(loanModel.getLoanId());
        loanResponse.setLoanStatus(loanModel.getApplicationStage());
        loanResponse.setProductName(loanModel.getProductName());
        loanResponse.setUpdatedOn(loanModel.getLastModifiedDate());
        loanResponse.setLoanRequestType(loanModel.getLoanRequestType());
        loanResponse.setLoanTypeName(loanModel.getLoanTypeName());
        loanResponse.setIsRecord(true);
        loanResponse.setReviewedBy(loanModel.getReviewedBy());
        loanResponse.setReviewedOn(loanModel.getReviewedDate());

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                "", "", loanModel.getLoanId().toString(), loanModel.getPrincipal().toString(), loanModel.getProductId().toString());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }


    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchLoansTiedToACustomerId(String customerId, Pageable pageable,
                                                                                               HttpServletRequest httpServletRequest, String token,
                                                                                               UserProfileDto userProfile, LoanFetchType fetchType) {
        mapper.registerModule(new JavaTimeModule());


        Page<LoanModel> loanModels;
        if (fetchType.equals(LoanFetchType.ACTIVE)) {

            //Fetch Active loans tied to a customer account number
            List<LoanStatus> loanStatuses = List.of(LoanStatus.DISBURSED);
            List<LoanActivityState> loanActivityStates = List.of(LoanActivityState.APPROVED, LoanActivityState.NON_PERFORMING, LoanActivityState.PERFORMING);
            loanModels = loanRepository.findAllByCustomerIdAndStatusInAndRequestStatusAndApplicationStageIn(customerId,
                    loanStatuses, RequestStatusEnum.ACTIVE, loanActivityStates, pageable);
        } else {
            loanModels = loanRepository.findAllByCustomerId(customerId, pageable);
        }

        Page<LoanResponseBodyDto> loanDtoPage = loanModels.map(model -> {

            List<LoanRepaymentScheduleModel> repaymentSchedules = repaymentScheduleRepository.findByLoanId(model.getLoanId());

            Double totalPrinciple = repaymentSchedules.stream()
                    .mapToDouble(LoanRepaymentScheduleModel::getPrincipal)
                    .sum();

            Double totalPrinciplePaid = repaymentSchedules.stream()
                    .mapToDouble(schedule -> Optional.ofNullable(schedule.getPrincipalPaid()).orElse(0.0))
                    .sum();

            Double totalInterest = repaymentSchedules.stream()
                    .mapToDouble(LoanRepaymentScheduleModel::getInterest)
                    .sum();

            Double totalInterestPaid = repaymentSchedules.stream()
                    .mapToDouble(schedule -> Optional.ofNullable(schedule.getInterestPaid()).orElse(0.0))
                    .sum();

            Double totalPenalty = repaymentSchedules.stream()
                    .mapToDouble(schedule -> Optional.ofNullable(schedule.getPenalty()).orElse(0.0))
                    .sum();

            Double totalPenaltyPaid = repaymentSchedules.stream()
                    .mapToDouble(schedule -> Optional.ofNullable(schedule.getPenaltyPaid()).orElse(0.0))
                    .sum();

            Optional<LoanRepaymentScheduleModel> nextScheduledRepayment = repaymentSchedules.stream()
                    .filter(repaymentSchedule -> repaymentSchedule.getDueDate().toLocalDate().isAfter(LocalDate.now()))
                    .findFirst();

            Boolean isMoratoriumActive = Boolean.FALSE;
            if (model.getIsMoratoriumReq()) {
                if (model.getMoratoriumExpiryDate() != null && model.getMoratoriumExpiryDate() != null) {
                    if (model.getMoratoriumExpiryDate().isAfter(LocalDate.now())) {
                        isMoratoriumActive = Boolean.TRUE;
                    }
                }
            }

            LoanRepaymentDto loanRepaymentDto = LoanRepaymentDto.builder()
                    .totalPrinciple(totalPrinciple)
                    .loanAccount(model.getLoanAccount())
                    .totalPrincipleBalance(totalPrinciple - totalPrinciplePaid)
                    .totalPrinciplePaid(totalPrinciplePaid)
                    .totalInterest(totalInterest)
                    .totalInterestPaid(totalInterestPaid)
                    .totalInterestBalance(totalInterest - totalInterestPaid)
                    .totalPenalty(totalPenalty)
                    .totalPenaltyPaid(totalPenaltyPaid)
                    .totalPenaltyBalance(totalPenalty - totalPenaltyPaid)
                    .moratoriumExpiryDate(model.getMoratoriumExpiryDate())
                    .isMoratoriumPeriodActive(isMoratoriumActive)
                    .nextRepaymentDate(nextScheduledRepayment.get().getDueDate())
                    .build();


            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(CommonUtil.convertModelToDto(model));
            loanResponse.setLoanRepayments(loanRepaymentDto);
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());
            loanResponse.setCreatedOn(model.getDateCreated());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"View", loanMap.toString(),
                    "", "", model.getLoanId().toString(), model.getPrincipal().toString(), model.getProductId().toString());

            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    public ResponseBodyWrapperDto<List<LoanSuggestionDto>> fetchLoanSuggestionByCustomerNameOrAccountNumber(String customerNameOrAccountNumber, Boolean isLoanRecord, UserProfileDto userProfile, HttpServletRequest httpServletRequest) {
        mapper.registerModule(new JavaTimeModule());
        List<LoanSuggestionDto> loanSuggestions = loanRepository.findAllByAcctNoLikeOrCustomerNameLike(customerNameOrAccountNumber.trim().toLowerCase(), isLoanRecord);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanSuggestions);
    }

    public Optional<LoanModel> getLoanByLoanIdIfPresent(UUID loanId) {
        return loanRepository.findByLoanId(loanId);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> routingLoans(RequestBodyWrapperLoanRoutingDto request, UUID loanId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        mapper.registerModule(new JavaTimeModule());
        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

        String branch = "HQ";
        if (userProfile != null && userProfile.getBranch_code() != null){
            branch = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        existingLoan.setIsLoanRequest(true);
        existingLoan.setReviewerBranch(branch);
        assert userProfile != null;
        existingLoan.setCreatedBy(userProfile.getEmail());
        existingLoan.setReviewedDate(getCurrentTimestamp());
        existingLoan.setReviewerComment(request.getRoutingComment());
        existingLoan.setLastModifiedById(userProfile.getId());
        existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        existingLoan.setLastModifiedDate(getCurrentTimestamp());

        existingLoan.setApplicationStage(request.getApprovalCode());

        LoanModel reroutedLoan = loanRepository.save(existingLoan);

        LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(reroutedLoan);

        try {
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, mapper.writeValueAsString(request),mapper.writeValueAsString(existingLoan),startTime,"routing-loans", loanMap.toString(),
                    "", "", loanId.toString(), existingLoan.getPrincipal().toString(), existingLoan.getProductId().toString());
        } catch (JsonProcessingException e) {
            log.error("LoanService | RoutingLoans | Exception: {}",e.getLocalizedMessage());
        }
        logLoanRoutingActivities(loanId, "Individual loan booking routed by " + userProfile.getUsername(), userProfile);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    @Async
    protected void logLoanRoutingActivities(UUID loanId, String method, UserProfileDto user) {
        assert user != null;
        loanActivityModel.setCreatedBy(user.getEmail());
        loanActivityModel.setLoanId(loanId);
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction("IN ISSUE");
        loanActivityModel.setCreatedById(user.getId());
        loanActivityModel.setLastModifiedDate(getCurrentTimestamp());
        loanActivityModel.setCommentText(method);
        loanActivityModel.setTenantId(user.getTenant_id());

        loanActivityRepository.save(loanActivityModel);
    }

    public BigDecimal convertToWeeks(BigDecimal value, LoanTenorPeriod duration) {
        Duration durationObj;
        switch (duration) {
            case HOURS:
                durationObj = Duration.ofHours(value.longValue());
                break;
            case DAYS:
                durationObj = Duration.ofDays(value.longValue());
                break;
            case WEEKS:
                return BigDecimal.valueOf(value.longValue());
            case MONTHS:
                durationObj = Duration.ofDays(value.longValue() * 30);
                break;
            case YEARS:
                durationObj = Duration.ofDays(value.longValue() * 365);
                break;
            default:
                throw new BadRequestException("Invalid duration: " + duration);
        }

        return BigDecimal.valueOf(durationObj.toDays())
                .divide(BigDecimal.valueOf(7), 2, RoundingMode.HALF_UP);
    }

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    private boolean isBetween(BigDecimal value, BigDecimal minValue, BigDecimal maxValue) {
        return value.compareTo(minValue) >= 0 && value.compareTo(maxValue) <= 0;
    }

    private boolean isLoanTenorWithinProductMinAndMax(LoanDto loan, ProductResponseDto.ProductDataDto product) {
        return isBetween(convertToWeeks(BigDecimal.valueOf(loan.getTenorValue()), loan.getTenorPeriod()), convertToWeeks(BigDecimal.valueOf(product.getMinLoanTenure()), product.getMinLoanTenurePeriod()), convertToWeeks(BigDecimal.valueOf(product.getMaxLoanTenure()), product.getMaxLoanTenurePeriod()));
    }

    private boolean isPrincipalAmountWithinProductMinAndMax(LoanDto updatedLoan, ProductResponseDto.ProductDataDto productModel) {
        return isBetween(updatedLoan.getPrincipal(), BigDecimal.valueOf(productModel.getMinLoanPrincipal()), BigDecimal.valueOf(productModel.getMaxLoanPrincipal()));
    }

    // Helper method to get null property names
    private String[] getNullPropertyNames(Object source) {
        final BeanWrapper src = new BeanWrapperImpl(source);
        java.beans.PropertyDescriptor[] pds = src.getPropertyDescriptors();

        Set<String> emptyNames = new HashSet<>();
        for (java.beans.PropertyDescriptor pd : pds) {
            Object srcValue = src.getPropertyValue(pd.getName());
            if (srcValue == null) emptyNames.add(pd.getName());
        }

        String[] result = new String[emptyNames.size()];
        return emptyNames.toArray(result);
    }

    public LoanRequestModel toDraftEntity(LoanDraftDto loanDraftDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDraftDto, LoanRequestModel.class);
    }

    /**
     * Gets an early date by specified period and periodType
     *
     * @param periodType - possible value can be of days, months, weeks, or years
     * @param period
     * @return
     */
    public String getStartDate(int period, String periodType) {

        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("YYYY-MM-dd");
        LocalDate startDate = null;
        LocalDate today = LocalDate.now();

        switch (periodType.toLowerCase()) {
            case "day(s)" -> startDate = today.minusDays(period);
            case "week(s)" -> startDate = today.minusWeeks(period);
            case "month(s)" -> startDate = today.minusMonths(period);
            case "year(s)" -> startDate = today.minusYears(period);
        }

        if (startDate == null) {
            throw new BadRequestException("Valid Earn Period(e.g Days, Weeks, Months, or Years) must be specified in Eligibility Criteria section for loan booking to succeed.");
        }
        return dateTimeFormatter.format(startDate);
    }

    private LoanDto convertToLoanDto(LoanModel loanModel) {
        // Convert LoanModel to LoanDto
        LoanDto loanDto = new LoanDto();
        BeanUtils.copyProperties(loanModel, loanDto);
        return loanDto;
    }

    private LoanDto convertToLoanDto(LoanRequestModel loanRequestModel) {
        // Convert LoanModel to LoanDto
        LoanDto loanDto = new LoanDto();
        BeanUtils.copyProperties(loanRequestModel, loanDto);
        return loanDto;
    }

    private Map<String, String> getChangedFields(LoanDto original, LoanDto updated) {
        Map<String, String> changes = new HashMap<>();
        try {
            for (Field field : LoanDto.class.getDeclaredFields()) {
                field.setAccessible(true);
                Object originalValue = field.get(original);
                Object updatedValue = field.get(updated);
                if (originalValue != null && !originalValue.equals(updatedValue)) {
                    changes.put(field.getName(), "from: " + originalValue + " to: " + updatedValue);
                } else if (originalValue == null && updatedValue != null) {
                    changes.put(field.getName(), "from: null to: " + updatedValue);
                }
            }
        } catch (IllegalAccessException e) {
            log.error("Error accessing fields for change detection: ", e);
        }
        return changes;
    }

    private void updateLoanRequestForReview(LoanRequestModel loanRequestModel, UserProfileDto userProfile) {
        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
        loanRequestModel.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setLastModifiedById(userProfile.getId());
        loanRequestModel.setIsLoanRequest(true);
    }

    private LoanCheckerRequestDto createCheckerRequestDto() {
        LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
        checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
        checkerRequestDto.setApproverComment("Superuser approval");
        return checkerRequestDto;
    }

    private void populateAuditLog(SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService,
                                  String token, UserProfileDto userProfile, HttpServletRequest httpServletRequest,
                                  Object responseBody, Object original, LocalDateTime startTime, StringBuilder changedFields, String debitAccountLedgers,
                                  String creditAccountLedgers, String loanEntryInformation, String loanAmount, String loanProduct) throws JsonProcessingException {

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, mapper.writeValueAsString(responseBody), mapper.writeValueAsString(original), startTime, "New Booking", changedFields.toString(),
                debitAccountLedgers, creditAccountLedgers, loanEntryInformation, loanAmount, loanProduct);
    }
}
