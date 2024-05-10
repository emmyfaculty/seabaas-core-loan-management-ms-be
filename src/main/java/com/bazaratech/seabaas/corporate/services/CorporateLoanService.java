package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanDraftDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.corporate.dto.CorporateLoanDraftDto;
import com.bazaratech.seabaas.corporate.dto.request.CorporateLoanDto;
import com.bazaratech.seabaas.corporate.dto.request.CorporateLoanCheckerRequestDto;
import com.bazaratech.seabaas.corporate.dto.request.CorporateLoanRoutingDto;
import com.bazaratech.seabaas.corporate.dto.request.CorporateRequestBodyWrapper;
import com.bazaratech.seabaas.corporate.dto.request.CorporateRequestWrapperDraftDto;
import com.bazaratech.seabaas.corporate.dto.response.CorporateLoanResponseBodyDto;
import com.bazaratech.seabaas.corporate.dto.response.CorporateLoanResponseDto;
import com.bazaratech.seabaas.corporate.models.CorporateDisbursementTranchesModel;
import com.bazaratech.seabaas.corporate.models.CorporateLoanActivityModel;
import com.bazaratech.seabaas.corporate.models.CorporateLoanModel;
import com.bazaratech.seabaas.corporate.models.CorporateSystemEventsAuditModel;
import com.bazaratech.seabaas.corporate.repository.CorporateLoanActivityRepository;
import com.bazaratech.seabaas.corporate.repository.CorporateLoanActorsRepository;
import com.bazaratech.seabaas.corporate.repository.CorporateLoanAssetRepository;
import com.bazaratech.seabaas.corporate.repository.CorporateLoanRepository;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.LoanCheckerRequestDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDraftDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperLoanRoutingDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.LoanSuggestionDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanActorTypeEnum;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanActivityRepository;
import com.bazaratech.seabaas.repository.LoanActorsRepository;
import com.bazaratech.seabaas.repository.LoanAssetRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import com.bazaratech.seabaas.util.LoanAccountNumberGenerator;
import com.bazaratech.seabaas.util.ModelMapperUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonLoanActorsRecorder.populateLoanActorObject;
import static com.bazaratech.seabaas.util.CommonUtil.convertModelToDto;
import static com.bazaratech.seabaas.util.CommonUtil.extractBranchCode;
import static com.bazaratech.seabaas.util.CommonUtil.getLoanResponseBodyDto;
import static com.bazaratech.seabaas.util.CommonUtil.getUserDetails;
import static com.bazaratech.seabaas.util.CommonUtil.updateGateKeeperFields;
import static com.bazaratech.seabaas.util.SystemsAuditUtil.publishLogManagementEvents;

@Service
@Slf4j
public class CorporateLoanService {
    public static HashMap<String, String> tokenMap = new HashMap<>();
    private final LoanRepository loanRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final ModelMapper modelMapper;
    private final CorporateDisbursementMethodService disbursementMethodService;
    private final SystemEventsAuditService systemEventsAuditService;
    private final RetrieveProductDetails retrieveProductDetails;
    private final CorporateLoanDisbursementService loanDisbursementService;
    private final LoanActorsRepository loanActorsRepository;
    private final LoanAssetRepository loanAssetRepository;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final AuditLogPublisherService auditLogPublisherService;
    private final SystemsAuditUtil systemsAuditUtil;
    LocalDateTime startTime = LocalDateTime.now();

    @Autowired
    public CorporateLoanService(LoanRepository loanRepository,
                       LoanActivityRepository loanActivityRepository,
                       ModelMapper modelMapper, CorporateDisbursementMethodService disbursementMethodService, SystemEventsAuditService systemEventsAuditService,
                       RetrieveProductDetails retrieveProductDetails, CorporateLoanDisbursementService loanDisbursementProcessor,
                       LoanActorsRepository loanActorsRepository, LoanAssetRepository loanAssetRepository, RetrieveUserDetailsService retrieveTokenDetails, AuditLogPublisherService auditLogPublisherService, SystemsAuditUtil systemsAuditUtil) {
        this.loanRepository = loanRepository;
        this.loanActivityRepository = loanActivityRepository;
        this.modelMapper = modelMapper;
        this.disbursementMethodService = disbursementMethodService;
        this.systemEventsAuditService = systemEventsAuditService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.loanDisbursementService = loanDisbursementProcessor;
        this.loanActorsRepository = loanActorsRepository;
        this.loanAssetRepository = loanAssetRepository;
        this.retrieveUserDetailsService = retrieveTokenDetails;
        this.auditLogPublisherService = auditLogPublisherService;
        this.systemsAuditUtil = systemsAuditUtil;
    }


    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoan(RequestBodyWrapperDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        ProductResponseDto product;
        //UserProfileDto userProfile;
        tokenMap.put("ACCESS_TOKEN", token);
        //retrieving the product to validate all the product related checks before creating the loan
        try {
            product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId(), token);
            //userProfile = getUserDetails(retrieveUserDetailsService, token);
        } catch (Exception e) {
            publishLogManagementEvents(auditLogPublisherService, token,userProfile,
                    startTime,"create-loan","Failed",httpServletRequest,"",request.toString());
            //log.info("LoanService | createLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.info("LoanService | createLoan | Exception: ", e);
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
        }

        // validate dates & percentages specified for disbursement tranches
        validateDisbursementTranchesInputs(request);

        if (disbursementMethodService.isDisbursementDateRequired(request.getLoan().getDisburseMethod()) &&
                (request.getLoan().getDisburseDate()).compareTo(new Timestamp(System.currentTimeMillis())) <= 0) {
            log.info("LoanService | createLoan | Error: {} cannot be scheduled in the past!", request.getLoan().getDisburseMethod());
            throw new BadRequestException(request.getLoan().getDisburseMethod() + " cannot be scheduled in the past. Revise the disbursement dates and try again!");
        }

        //check if the loan amount is within the product minimum and maximum loan principal
        if (isPrincipalAmountWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
            //check if the loan tenor is within the product minimum and maximum loan tenor
            if (isLoanTenorWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
                LoanModel loanModel = modelMapper.map(request.getLoan(), LoanModel.class);
                loanModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(request.getLoan().getTenorPeriod())));

                log.info("LoanService | Create | Decode Token: {}", new Gson().toJson(userProfile));
                if (request.getLoan().isTranchedDisbursementEnabled()) {
                    loanModel = populateDisbursementTranches(loanModel, request, userProfile);
                }

                loanModel.setSuperUser(userProfile.getIs_superuser());
                loanModel.setLoanAccount(null);
                loanModel.setIsLoanDraft(false);
                loanModel.setStatus(LoanStatus.PENDING_APPROVAL);
                loanModel.setIsLoanRequest(false);
                loanModel.setIsLoanRecord(false);
                loanModel.setProductName(product.getResponseData().getName());
                loanModel.setProductTypeId(product.getResponseData().getProductTypeId());
                loanModel.setProductTypeName(product.getResponseData().getProductTypeName());

                loanModel.setApplicationStage(LoanActivityState.INITIATED);
                loanModel.setDisbursementAccountSource(request.getLoan().getDisbursementAccountSource());
                updateGateKeeperFields(userProfile, loanModel);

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
                        expectedEarnedAmount = (earnValue.doubleValue() / 100) * loanDisbursementService.getNewPrincipleAfterEquityDeduction(loanModel);
                    }

                    TransactionResponseBodyDto responseBodyDto = accountTransactionsRetriever.fetchAllTransactionsByAccountIdAndTransactionType(
                            startDate, endDate, loanModel.getDisburseAcct(), "CR");

                    actualEarnedAmount = responseBodyDto.getTransactions().stream()
                            .filter(transaction -> transaction.getTransactionStatus().equalsIgnoreCase("successful"))
                            .mapToDouble(transaction -> transaction.getTransactionAmount().doubleValue())
                            .sum();

                    if (actualEarnedAmount < expectedEarnedAmount) {
                        throw new InsufficientFundsException(
                                String.format("Insufficient TurnOver. Earnings/TurnOver for account number: " +
                                        "%s  for the period: %s to %s is %s.%s which is less than required Turnover by: %s", loanModel.getDisburseAcct(), endDate, startDate, loanModel.getCurrency(), actualEarnedAmount, (expectedEarnedAmount - actualEarnedAmount)));
                    }

                    loanModel.setEarningDuration(earnPeriodValue);
                    loanModel.setTurnOverEarnPeriod(earnPeriod);
                    loanModel.setEarningType(earningType);
                    loanModel.setEarnValue(earnValue);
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
                    loanModel.setMoratoriumValue(1);

                loanModel.setRequestStatus(RequestStatusEnum.ACTIVE);
                LoanModel res;
                try {
                    res = loanRepository.save(loanModel);

                    //persist loan actors
                    loanActorsRepository.save(populateLoanActorObject(userProfile, LoanActorTypeEnum.INITIATOR, res.getLoanId()));

                    if (request.getCollateral() != null && !request.getCollateral().isEmpty()) {
                        associateCollateralsWithLoan(request, res.getLoanId());
                    }
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"create-loan");
                    //log.info("LoanService | createLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
                    //log loan activities
                    recordSystemsAuditEvent(request, userProfile, "createLoan", res.getLoanId(), LoanActivityState.INITIATED, httpServletRequest);
                } catch (Exception e) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"create-loan");
                    //log.info("LoanService | createLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
                    log.info("LoanService | createLoan | Exception: ", e);
                    throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
                }
                LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(res);

                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
            } else {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"create-loan");
                //log.info("LoanService | createLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
                log.error("LoanService | createLoan | Loan tenor is outside the range of the product minimum and the product maximum");
                throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
            }
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"create-loan");
            //log.info("LoanService | createLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.error("LoanService | createLoan | Loan amount is outside the range of the product minimum and the product maximum");
            throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
        }
    }

    private void validateDisbursementTranchesInputs(CorporateRequestBodyWrapper request) {
        // checks validation of trenches disbursement inputs
        if (request.getLoan().isTranchedDisbursementEnabled() && !request.getLoan().getDisbursementTranches().isEmpty()) {
            if (request.getLoan().getDisbursementTranches() == null) {
                log.error("LoanService | createLoan | Trenches Disbursement requires principal percentages and disbursement dates to be specified!");
                throw new BadRequestException("Trenches Disbursement requires principal percentages and disbursement dates to be specified!");
            }
            // throw exception if percentages specified across all trenches does not add up-to 100%
            if (request.getLoan().getDisbursementTranches().stream().mapToInt(tranch -> tranch.getPercentage()).sum() != 100) {
                log.error("LoanService | createLoan | Percentage Values specified in disbursement tranches must add up-to 100%");
                throw new BadRequestException("Percentage Values specified in disbursement tranches must add up-to 100%!");
            }
            // throw exception if equity amount exceeds the amount specified for the 1st trench disbursement.
            if (request.getLoan().getEquityContribution() != null) {
                CorporateLoanDto.DisbursementTranche firstDisbursementTranche = request.getLoan().getDisbursementTranches().stream().min(Comparator.comparing(CorporateLoanDto.DisbursementTranche::getScheduledDisbursementDate)).get();
                double firstTranchDisbursementAmount = (firstDisbursementTranche.getPercentage() / 100.00) * request.getLoan().getPrincipal().doubleValue();
                double equityContributionAmount = (request.getLoan().getEquityContribution().doubleValue() / 100.00) * request.getLoan().getPrincipal().doubleValue();
                if (firstTranchDisbursementAmount < equityContributionAmount) {
                    log.error("LoanService | createLoan | Equity contribution amount cannot be more than amount specified for the 1st Trench disbursement!");
                    throw new BadRequestException("Equity contribution amount cannot be more than amount specified for the 1st Trench disbursement!");
                }
            }
        }
    }

    public CorporateLoanModel populateDisbursementTranches(CorporateLoanModel loanModel, CorporateRequestBodyWrapper request, UserProfileDto userProfile) {
        Collection<CorporateDisbursementTranchesModel> tranchesModels = request.getLoan().getDisbursementTranches().stream()
                .map((tranch) -> {
                    CorporateDisbursementTranchesModel disbursementTranchesModel = new CorporateDisbursementTranchesModel();
                    if (tranch.getScheduledDisbursementDate() == null || !tranch.getScheduledDisbursementDate().toLocalDateTime().isAfter(LocalDateTime.now())) {
                        log.error("LoanService | createLoan | Valid date must be specified for every trench disbursement entry specified. Date cannot be null or before the current date");
                        throw new BadRequestException("Valid date must be specified for every trench disbursement entry specified. Date cannot be null or before the current date!");
                    }
                    disbursementTranchesModel.setScheduledDisbursementDate(tranch.getScheduledDisbursementDate().toLocalDateTime());
                    disbursementTranchesModel.setPercentage(tranch.getPercentage());
                    disbursementTranchesModel.setCreatedBy(userProfile.getUsername());
                    disbursementTranchesModel.setCreatedById(userProfile.getId());
                    disbursementTranchesModel.setDateCreated(LocalDateTime.now());
                    disbursementTranchesModel.setLoanId(loanModel);
                    return disbursementTranchesModel;
                }).collect(Collectors.toList());

        loanModel.setDisbursementTranches(tranchesModels);
        loanModel.setTranchedDisbursementEnabled(true);
        return loanModel;
    }

    private void associateCollateralsWithLoan(CorporateRequestBodyWrapper request, UUID loanId) {
    private void associateCollateralsWithLoan(RequestBodyWrapperDto request, UUID loanId) {

        request.getCollateral().forEach(collateralId -> loanAssetRepository.findById(collateralId)
                .ifPresent(asset -> {
                    asset.setLoanId(loanId);
                    loanAssetRepository.save(asset);
                }));
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanReview(UUID loanId, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        LoanModel loanModel = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new NotFoundException("No loan with loan id: " + loanId + " found"));

        LoanResponseBodyDto loanResponse;

        if (loanModel.getApplicationStage().equals(LoanActivityState.INITIATED)) {
            loanModel.setApplicationStage(LoanActivityState.IN_REVIEW);

            loanModel.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            loanModel.setLastModifiedById(userProfile.getId());

            loanModel.setIsLoanRequest(true);
            if (loanModel.getSuperUser()) {
                LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
                checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
                checkerRequestDto.setApproverComment("Superuser approval");

                logLoanActivities(null, loanId, LoanActivityState.IN_REVIEW, "Individual loan booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW");

                loanResponse = initiateDisbursementAndApproval(loanModel, userProfile, checkerRequestDto, httpServletRequest, token);

                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
            }

            LoanModel result = loanRepository.save(loanModel);
            loanResponse = getLoanResponseBodyDto(result);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"create-loan");
            //log.info("LoanService | requestLoanReview | AuditLog Response: {}", new Gson().toJson(responseDto));
            logLoanActivities(null, loanId, LoanActivityState.IN_REVIEW, "Individual loan booking initiated by " + userProfile.getFirstname(), userProfile,"REVIEW");
            recordSystemsAuditEvent(null, userProfile, "requestLoanApproval", loanId, LoanActivityState.IN_REVIEW, httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
        } else {
            log.error("LoanService | requestLoanApproval | No loan with loan id: " + loanId + " in the requested state");
            throw new BadRequestException("No loan with loan id: " + loanId + " in the requested state");
        }
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoan(UUID loanId, RequestBodyWrapperDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        tokenMap.put("ACCESS_TOKEN", token);
        LoanDto updatedLoan = request.getLoan();
        ProductResponseDto product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId(), token);

        Optional<LoanModel> existingLoanOptional = loanRepository.findById(loanId);

        if (existingLoanOptional.isEmpty()) {
            log.error("LoanService | updateLoan | Loan with Loan Id:" + loanId + " not found");
            throw new NotFoundException("Loan with Loan Id:" + loanId + " not found");
        }
        LoanModel existingLoan = existingLoanOptional.get();
        // Copy non-null properties from updatedLoan to existingLoan
        BeanUtils.copyProperties(updatedLoan, existingLoan, getNullPropertyNames(updatedLoan));
        if (updatedLoan.getPrincipal() != null && isPrincipalAmountWithinProductMinAndMax(updatedLoan, product.getResponseData())) {
            //check if the loan tenor is within the product minimum and maximum loan tenor
            if (isLoanTenorWithinProductMinAndMax(updatedLoan, product.getResponseData())) {
                //validate disbursement details
                boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(updatedLoan.getDisburseMethod());

                if ((updatedLoan.getDisburseDate() == null || request.getLoan().getDisburseDate().toString().isEmpty()) && disbursementStatus) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"update-loan");
                    log.error("LoanService | updateLoan | Disbursement option selected requires disbursement date which is not provided!");
                    throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                }

                if (!product.getResponseData().getCurrency().equalsIgnoreCase(request.getLoan().getCurrency())) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"update-loan");
                    //log.error("LoanService | updateLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
                    log.error("LoanService | updateLoan | The currency of the selected product does not match the provided currency.");
                    throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                }
                if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"update-loan");
                    //log.error("LoanService | updateLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
                    log.error("LoanService | updateLoan | The moratorium value must be greater than 0.");
                    throw new BadRequestException("The moratorium value must be greater than 0.");
                }

                existingLoan.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                existingLoan.setLastModifiedById(userProfile.getId());
                existingLoan.setLastModifiedDate(getCurrentTimestamp());
                existingLoan.setLoanAccount(null);
                existingLoan.setIsLoanDraft(false);
                existingLoan.setProductName(product.getResponseData().getName());
                existingLoan.setProductTypeId(product.getResponseData().getProductTypeId());
                existingLoan.setProductTypeName(product.getResponseData().getProductTypeName());


                LoanModel updated = loanRepository.save(existingLoan);

                LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(updated);

                systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"update-loan");
                //log.error("LoanService | updateLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
                logLoanActivities(request, loanId, LoanActivityState.UPDATED, "Individual loan booking updated by " + userProfile.getFirstname(), userProfile, "REVIEW");
                recordSystemsAuditEvent(request, userProfile, "updateLoan", loanId, LoanActivityState.UPDATED, httpServletRequest);

                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

            } else {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"update-loan");
                //log.error("LoanService | updateLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
                log.error("LoanService | updateLoan | Loan tenor is outside the range of the product minimum and the product maximum.");
                throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
            }
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"update-loan");
            //log.error("LoanService | updateLoan | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.error("LoanService | updateLoan | Loan amount is outside the range of the product minimum and the product maximum.");
            throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
        }
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> confirmLoanAction(UUID loanId, LoanCheckerRequestDto request,
                                                                         HttpServletRequest httpServletRequest, final String accessToken, UserProfileDto userProfile) {

        LoanModel existingLoan = loanRepository.findByLoanIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(loanId, LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, true)
                .orElseThrow(() -> new NotFoundException("Loan request with Application State[IN_REVIEW] and Loan Id:" + loanId + " not found"));

        String branchCode = "HQ";
        if (userProfile != null && userProfile.getBranch_code() != null){
            branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        assert userProfile != null;
        existingLoan.setReviewedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
        existingLoan.setReviewedById(userProfile.getId());
        existingLoan.setReviewedDate(getCurrentTimestamp());
        existingLoan.setReviewer(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        existingLoan.setReviewerBranch(branchCode);
        LoanResponseBodyDto loanResponse;

        loanResponse = initiateDisbursementAndApproval(existingLoan, userProfile, request, httpServletRequest, accessToken);

        //check if interest accrual is set to ON_REQUEST_APPROVAL
        // if(updatedLoan.getInterestAccrualOption().equals(InterestAccrualOptionEnum.ON_REQUEST_APPROVAL)){
        //     eodService.interestAccrualOnDisbursment(updatedLoan,httpServletRequest);
        // }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,accessToken,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"loan-review");
        //log.error("LoanService | confirmLoanAction | AuditLog Response: {}", new Gson().toJson(responseDto));
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

    }

    private LoanResponseBodyDto initiateDisbursementAndApproval(LoanModel existingLoan, UserProfileDto userProfile, LoanCheckerRequestDto request, HttpServletRequest httpServletRequest, String accessToken) {
        UUID loanId = existingLoan.getLoanId();
        loanActorsRepository.save(populateLoanActorObject(userProfile, LoanActorTypeEnum.REVIEWER, loanId));
        LoanResponseBodyDto loanResponse;
        LoanModel updatedLoan;
        // check if loan disbursement is set to disbursed on SCHEDULED_DISBURSEMENT_DATE or upon approval

        if (disbursementMethodService.isDisbursementDateRequired(existingLoan.getDisburseMethod()) &&
                (existingLoan.getDisburseDate()).compareTo(Timestamp.valueOf(LocalDateTime.now())) > 0) {
            existingLoan.setDisburseDate(Timestamp.valueOf(existingLoan.getDisburseDate().toString()));
            updatedLoan = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoan);
            loanRepository.save(updatedLoan);

            loanResponse = getLoanResponseBodyDto(updatedLoan);
            RequestBodyWrapperDto requestBodyWrapperDto = new RequestBodyWrapperDto();

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,accessToken,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"review-loan");
            //log.info("LoanService | initiateDisbursementAndApproval | AuditLog Response: {}", new Gson().toJson(responseDto));

            logLoanActivities(requestBodyWrapperDto, loanId, request.getApprovalStatus(), "Individual loan booking reviewed by " + userProfile.getFirstname(), userProfile,"DISBURSEMENT");
            recordSystemsAuditEvent(requestBodyWrapperDto, userProfile, "confirmAction", loanId, request.getApprovalStatus(), httpServletRequest);

        } else {
            //update the loan object and send the update loan object to "disbursementToCustomer" method. At this stage, we should persist the changes to DB until loan is fully disbursed
            updatedLoan = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoan);
            loanDisbursementService.disburseLoanToCustomer(updatedLoan, accessToken);

            loanResponse = getLoanResponseBodyDto(updatedLoan);
            RequestBodyWrapperDto requestBodyWrapperDto = new RequestBodyWrapperDto();
            logLoanActivities(requestBodyWrapperDto, loanId, LoanActivityState.PERFORMING, "Individual loan approved and disbursed by " + userProfile.getFirstname(), userProfile,"");

            recordSystemsAuditEvent(requestBodyWrapperDto, userProfile,"disburseLoan", loanId, LoanActivityState.PERFORMING, httpServletRequest);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,accessToken,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(existingLoan)),startTime,"loan-approval-disbursement");
            //log.info("LoanService | initiateDisbursementAndApproval | AuditLog Response: {}", new Gson().toJson(responseDto));
        }

        return loanResponse;
    }

    private LoanModel changeLoanObjectStatusToApproved(LoanActivityState loanActivityState, String comment, UserProfileDto user, LoanModel existingLoan) {

        existingLoan.setStatus(LoanStatus.CLOSED_REJECTED);
        String branchCode = "HQ";
        if (user.getBranch_code() != null && !user.getBranch_code().isEmpty()){
            branchCode = extractBranchCode(user.getBranch_code().get(0));
        }
        if (loanActivityState.equals(LoanActivityState.APPROVED)) {
            String loanAccountNumber = LoanAccountNumberGenerator
                    .generateLoanAccountNumber(existingLoan.getDateCreated(),
                            existingLoan.getCustomerId(),
                            existingLoan.getPrincipal(),
                            existingLoan.getCurrency(),
                            existingLoan.getProductId(), existingLoan.getLoanId());

            existingLoan.setLoanAccount(loanAccountNumber);
            existingLoan.setStatus(LoanStatus.APPROVED);
        }
        String userFullname = String.format("%s %s",user.getFirstname(), user.getLastname());
        existingLoan.setReviewedBy(userFullname);
        existingLoan.setReviewedById(user.getId());
        existingLoan.setReviewedDate(getCurrentTimestamp());
        existingLoan.setReviewerBranch(branchCode);
        existingLoan.setReviewerComment(comment);
        existingLoan.setLastModifiedBy(userFullname);
        existingLoan.setLastModifiedById(user.getId());
        existingLoan.setLastModifiedDate(getCurrentTimestamp());
        existingLoan.setApplicationStage(loanActivityState);
        return existingLoan;
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> deleteLoan(UUID loanId, String token, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        Optional<LoanModel> existingLoanOptional = loanRepository.findById(loanId);
        //.orElseThrow(() -> new NotFoundException("Loan with loan id: " + loanId + " not found"));
        assert existingLoanOptional.isPresent();
        LoanModel existingLoan = existingLoanOptional.get();

        if (existingLoan.getCreatedById().equals(userProfile.getId())) {
            existingLoan.setRequestStatus(RequestStatusEnum.INACTIVE);
            existingLoan.setDeleteBy(userProfile.getUsername());
            existingLoan.setDeletedById(userProfile.getId());
            existingLoan.setDeletedDate(getCurrentTimestamp());
            existingLoan.setApplicationStage(LoanActivityState.DELETED);
            existingLoan.setLastModifiedBy(userProfile.getUsername());
            existingLoan.setLastModifiedById(userProfile.getId());
            existingLoan.setLastModifiedDate(getCurrentTimestamp());
            existingLoan.setIsLoanRequest(false);
            existingLoan.setIsLoanRecord(false);

            LoanModel newPayload = loanRepository.save(existingLoan);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(existingLoan),new Gson().toJson(convertModelToDto(newPayload)),startTime,"delete-loan");
            logLoanActivities(request, loanId, LoanActivityState.CANCELLED, "Individual loan booking deleted by " + userProfile.getFirstname(), userProfile, "");
            recordSystemsAuditEvent(request, userProfile, "deleteLoan", loanId, LoanActivityState.DELETED, httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), new LoanResponseBodyDto());
        }else{
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(existingLoan),null,startTime,"delete-loan");
            throw new BadRequestException("Deletion denied! You cannot delete a loan that you did not initiate.");
        }

    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrieveLoanByLoanId(UUID loanId, String token, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

        LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(existingLoan);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"retrieve-by-loanId");
        //log.error("LoanService | retrieveLoanByLoanId | AuditLog Response: {}", new Gson().toJson(responseDto));
        recordSystemsAuditEvent(request, userProfile, "retrieveLoanByLoanId", loanId, LoanActivityState.RETRIEVE, httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> retrieveLoanByProductId(UUID productId, RequestBodyWrapperDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        List<LoanResponseBodyDto> existingLoan = loanRepository.findByProductIdAndRequestStatusOrderByDateCreatedDesc(productId, RequestStatusEnum.ACTIVE)
                .stream().map(model -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"retrieve-by-productId");
                    //log.info("LoanService | retrieveLoanByLoanId | AuditLog Response: {}", new Gson().toJson(responseDto));
                    recordSystemsAuditEvent(request, userProfile,"retrieveLoanByProductId", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);

                    return loanResponse;
                }).toList();


        if (existingLoan.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"retrieve-by-productId");
            //log.error("LoanService | retrieveLoanByLoanId | AuditLog Response: {}", new Gson().toJson(responseDto));
            throw new NotFoundException("Loan with product id: " + productId + " not found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoan);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoanDraft(RequestBodyWrapperDraftDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        ProductResponseDto product;
        LoanModel draftLoan = toDraftEntity(request.getLoan());
        if (request.getLoan() != null && request.getLoan().getProductId() != null) {
            product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId(), token);
            draftLoan.setProductName(product.getResponseData().getName());
        }
        draftLoan.setApplicationStage(LoanActivityState.DRAFT);

        updateGateKeeperFields(userProfile, draftLoan);

        draftLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
        draftLoan.setIsLoanDraft(true);
        draftLoan.setIsLoanRequest(true);

        LoanResponseBodyDto loanResponse;
        try {
            draftLoan.setLoanAccount(null);

            LoanModel draft = loanRepository.save(draftLoan);
            loanResponse = getLoanResponseBodyDto(draft);

            loanActorsRepository.save(populateLoanActorObject(userProfile, LoanActorTypeEnum.INITIATOR, draft.getLoanId()));

            logLoanActivities(new Gson().fromJson(new Gson().toJson(request),RequestBodyWrapperDto.class), draft.getLoanId(), LoanActivityState.DRAFT, "Individual loan draft initiated  by " + userProfile.getFirstname(), userProfile, "");
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"create-loan-draft");
            //log.info("LoanService | createLoanDraft | AuditLog Response: {}", new Gson().toJson(responseDto));
            recordSystemsAuditDraftEvent(request, userProfile, "createLoanDraft", draft.getLoanId(), LoanActivityState.DRAFT, httpServletRequest);
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"create-loan-draft");
            //log.error("LoanService | createLoanDraft | AuditLog Response: {}", new Gson().toJson(responseDto));
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator. Error: " + e.getMessage());
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoanDraft(UUID loanId, RequestBodyWrapperDraftDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        Optional<LoanModel> existingLoanOptional = loanRepository.findByLoanIdAndRequestStatus(loanId, RequestStatusEnum.ACTIVE);
        if (existingLoanOptional.isEmpty())
            throw new NotFoundException("Loan with Loan Id:" + loanId + " not found");

        LoanModel existingLoan = existingLoanOptional.get();

        LoanDraftDto updatedLoanDraft = request.getLoan();
        if (request.getLoan() != null && request.getLoan().getProductId() != null) {
            ProductResponseDto product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId(), token);
            existingLoan.setProductName(product.getResponseData().getName());
        }
        // Copy non-null properties from updatedLoan to existingLoan
        assert updatedLoanDraft != null;
        BeanUtils.copyProperties(updatedLoanDraft, existingLoan, getNullPropertyNames(updatedLoanDraft));

        existingLoan.setApplicationStage(LoanActivityState.DRAFT);

        existingLoan.setLastModifiedDate(getCurrentTimestamp());
        existingLoan.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
        existingLoan.setLastModifiedById(userProfile.getId());

        existingLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
        existingLoan.setIsLoanDraft(true);
        existingLoan.setIsLoanRequest(true);

        LoanResponseBodyDto loanResponse;
        try {
            existingLoan.setLoanAccount(null);

            LoanModel draft = loanRepository.save(existingLoan);
            loanResponse = getLoanResponseBodyDto(draft);

            logLoanActivities(new Gson().fromJson(new Gson().toJson(request),RequestBodyWrapperDto.class), draft.getLoanId(), LoanActivityState.DRAFT, "Individual loan draft updated by " + userProfile.getFirstname(), userProfile,"book-loan");

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"update-loan-draft");
            //log.error("LoanService | updateLoanDraft | AuditLog Response: {}", new Gson().toJson(responseDto));
            recordSystemsAuditDraftEvent(request, userProfile,"updateLoanDraft", draft.getLoanId(), LoanActivityState.DRAFT, httpServletRequest);

        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"update-loan-draft");
            //log.error("LoanService | updateLoanDraft | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.info("LoanService | updateLoanDraft | Exception: " + e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Please contact the system administrator: " + e.getLocalizedMessage());
        }


        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> fetchAllLoanDrafts(RequestBodyWrapperDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        List<LoanResponseBodyDto> existingLoanDraft = loanRepository.findByIsLoanDraftAndRequestStatus(true, RequestStatusEnum.ACTIVE).stream()
                .map(loanDraft -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(loanDraft);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(loanDraft)),startTime,"fetch-all-loan-drafts");
                    //log.info("LoanService | fetchAllLoanDrafts | AuditLog Response: {}", new Gson().toJson(responseDto));

                    recordSystemsAuditEvent(request, userProfile, "fetchAllLoanDrafts", loanDraft.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                }).collect(Collectors.toList());
        if (existingLoanDraft.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"fetch-all-loan-drafts");
            //log.info("LoanService | fetchAllLoanDrafts | AuditLog Response: {}", new Gson().toJson(responseDto));
            throw new NotFoundException("No loan draft found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoanDraft);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> filterLoans(UUID loanId, String token, UUID product, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        List<LoanResponseBodyDto> loanList = loanRepository.findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(product, loanId, RequestStatusEnum.ACTIVE)
                .stream()
                .map(model -> {

                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(model)),startTime,"fetch-all-loan-drafts");
                    //log.info("LoanService | filterLoans | AuditLog Response: {}", new Gson().toJson(responseDto));

                    recordSystemsAuditEvent(request, userProfile,"filterLoans", loanId, LoanActivityState.RETRIEVE, httpServletRequest);

                    return loanResponse;
                })
                .toList();
        if (loanList.isEmpty()) {
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"fetch-all-loan-drafts");
            //log.info("LoanService | filterLoans | AuditLog Response: {}", new Gson().toJson(responseDto));

            throw new NotFoundException("There are no loans for the productId or loanId provided");
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanList);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoans(Pageable pageable, String token, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {

        UserProfileDto userProfile = getUserDetails(retrieveUserDetailsService, token);

        Page<LoanResponseBodyDto> loanBody = loanRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                .map(model -> {

                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);

                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(model)),startTime,"fetch-all-loan");
                    //log.info("LoanService | fetchAllLoans | AuditLog Response: {}", new Gson().toJson(responseDto));

                    recordSystemsAuditEvent(request, userProfile,"getAllLoans", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);

                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> findLoanDraftByUserId(UUID userId, String token, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        List<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(userId, LoanActivityState.DRAFT, RequestStatusEnum.ACTIVE)
                .stream().map(model -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(model)),startTime,"find-loan-drafts-by-userId");
                    //log.info("LoanService | findLoanDraftByUserId | AuditLog Response: {}", new Gson().toJson(responseDto));
                    recordSystemsAuditEvent(request, userProfile, "findLoanDraftByUserId", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
                    return loanResponse;
                }).toList();
        if (loans.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"find-loan-drafts-by-userId");
            //log.error("LoanService | findLoanDraftByUserId | AuditLog Response: {}", new Gson().toJson(responseDto));
            throw new NotFoundException("No loan drafts for user: " + userId + " found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> listAllPendingLoans(Pageable pageable, String token, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        Page<LoanResponseBodyDto> loans = loanRepository.findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, pageable)
                .map(model -> {

                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(model)),startTime,"list-all-pending-loans");
                    //log.info("LoanService | listAllPendingLoans | AuditLog Response: {}", new Gson().toJson(responseDto));
                    recordSystemsAuditEvent(request, userProfile,"listAllPendingLoans", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);

                    return loanResponse;
                });
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> filterByLoanStatus(LoanActivityState loanStatus, Pageable pageable, String token, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        Page<LoanResponseBodyDto> loanBody = loanRepository.findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(loanStatus, RequestStatusEnum.ACTIVE, true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model);

                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),new Gson().toJson(convertModelToDto(model)),startTime,"list-all-pending-loans");
                    //log.info("LoanService | filterByLoanStatus | AuditLog Response: {}", new Gson().toJson(responseDto));

                    recordSystemsAuditEvent(request, userProfile,"filterByLoanStatus", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);

                    return loanResponse;
                });
        if (loanBody.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"list-all-pending-loans");
            //log.info("LoanService | filterByLoanStatus | AuditLog Response: {}", new Gson().toJson(responseDto));

            throw new NotFoundException("No loan record(s) with status: " + loanStatus + " found");
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanActivityState>> fetchAllLoanStatuses(RequestBodyWrapperDto request, String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"list-all-pending-loans");
        //log.info("LoanService | fetchAllLoanStatuses | AuditLog Response: {}", new Gson().toJson(responseDto));
        recordSystemsAuditEvent(request, userProfile, "fetchAllLoanStatuses", UUID.randomUUID(), LoanActivityState.RETRIEVE, httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), Arrays.asList(LoanActivityState.values()));
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchActiveLoansTiedToAnAccountNumber(String accountNumber, Pageable pageable,
                                                                                                   RequestBodyWrapperDto request,
                                                                                                   HttpServletRequest httpServletRequest, String token, UserProfileDto userProfile) {

        //Fetch Active loans tied to a customer account number
        List<LoanStatus> loanStatuses = List.of(LoanStatus.APPROVED, LoanStatus.DISBURSED);
        List<LoanActivityState> loanActivityStates = List.of(LoanActivityState.APPROVED, LoanActivityState.NON_PERFORMING, LoanActivityState.PERFORMING);

        Page<LoanModel> loanModels = loanRepository.findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(accountNumber,
                loanStatuses, RequestStatusEnum.ACTIVE, loanActivityStates, pageable);

        Page<LoanResponseBodyDto> loanDtoPage = loanModels.map(model -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(convertModelToDto(model));
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"list-all-active-loans");
            //log.info("LoanService | fetchActiveLoansTiedToAnAccountNumber | AuditLog Response: {}", new Gson().toJson(responseDto));

            recordSystemsAuditEvent(request, userProfile,  "fetchActiveLoansTiedToAnAccountNumber", model.getLoanId(), LoanActivityState.RETRIEVE, httpServletRequest);
            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    public ResponseBodyWrapperDto<List<LoanSuggestionDto>> fetchLoanSuggestionByCustomerNameOrAccountNumber(String customerNameOrAccountNumber, Boolean isLoanRecord) {

        List<LoanSuggestionDto> loanSuggestions = loanRepository.findAllByAcctNoLikeOrCustomerNameLike(customerNameOrAccountNumber.trim().toLowerCase(), isLoanRecord);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanSuggestions);
    }

    public Optional<LoanModel> getLoanByLoanIdIfPresent(UUID loanId) {
        return loanRepository.findByLoanId(loanId);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> routingLoans(UUID loanId, String token, RequestBodyWrapperLoanRoutingDto request, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {

        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

        String branch = "HQ";
        if (userProfile != null && userProfile.getBranch_code() != null){
            branch = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        existingLoan.setIsLoanRequest(true);
        existingLoan.setReviewerBranch(branch);
        existingLoan.setCreatedBy(userProfile.getEmail());
        existingLoan.setReviewedDate(getCurrentTimestamp());
        existingLoan.setReviewerComment(request.getRoutingComment());
        existingLoan.setLastModifiedById(userProfile.getId());
        existingLoan.setLastModifiedBy(userProfile.getUsername());
        existingLoan.setLastModifiedDate(getCurrentTimestamp());

        existingLoan.setApplicationStage(request.getApprovalCode());

        LoanModel reroutedLoan = loanRepository.save(existingLoan);

        LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(reroutedLoan);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"routing-loans");
        //log.info("LoanService | routingLoans | AuditLog Response: {}", new Gson().toJson(responseDto));
        logLoanRoutingActivities(request, loanId, "Individual loan booking routed by " + userProfile.getUsername(), userProfile);
        routingLoanSystemsAuditEvent(request, userProfile, loanId, httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    @Async
    protected void logLoanRoutingActivities(RequestBodyWrapperLoanRoutingDto request, UUID loanId, String method, UserProfileDto user) {

        LoanActivityModel loanActivityModel = new LoanActivityModel();
        loanActivityModel.setCreatedBy(user.getEmail());
        loanActivityModel.setLoanId(loanId);
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction(LoanActivityState.IN_ISSUE);
        loanActivityModel.setCreatedById(user.getId());
        loanActivityModel.setLastModifiedDate(getCurrentTimestamp());
        loanActivityModel.setCommentText(method);
        loanActivityModel.setTenantId(user.getTenant_id());

        loanActivityRepository.save(loanActivityModel);
    }

    @Async
    protected void logLoanActivities(RequestBodyWrapperDto request, UUID loanId, LoanActivityState state, String method, UserProfileDto user, String nextAction) {

        String username = user.getUsername() == null ? user.getEmail() : user.getUsername();

        LoanActivityModel loanActivityModel = new LoanActivityModel();
        loanActivityModel.setCreatedBy(username);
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

    // Method to convert LoanDto to LoanModel entity
    public LoanModel toEntity(LoanDto loanDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDto, LoanModel.class);
    }

    public LoanModel toDraftEntity(LoanDraftDto loanDraftDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDraftDto, LoanModel.class);
    }

    @Async
    public void recordSystemsAuditEvent(RequestBodyWrapperDto request, UserProfileDto user, String eventName, UUID loanId, LoanActivityState eventType, HttpServletRequest httpServletRequest) {

        String username = user.getUsername() == null ? user.getEmail() : user.getUsername();

        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(user.getId());
        systemEventsAuditModel.setActorUsername(username);
        systemEventsAuditModel.setCreatedBy(username);
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditService.createEvent(systemEventsAuditModel);
    }

    @Async
    protected void routingLoanSystemsAuditEvent(RequestBodyWrapperLoanRoutingDto request, UserProfileDto user, UUID loanId, HttpServletRequest httpServletRequest) {
        String username = user.getUsername() == null ? user.getEmail() : user.getUsername();

        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription("routingLoans");
        systemEventsAuditModel.setEventType(LoanActivityState.UPDATED);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(user.getId());
        systemEventsAuditModel.setActorUsername(username);
        systemEventsAuditModel.setCreatedBy(username);
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditService.createEvent(systemEventsAuditModel);
    }

    @Async
    protected void recordSystemsAuditDraftEvent(RequestBodyWrapperDraftDto request, UserProfileDto user, String eventName, UUID loanId, LoanActivityState eventType, HttpServletRequest httpServletRequest) {
        String username = user.getUsername() == null ? user.getEmail() : user.getUsername();
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(user.getId());
        systemEventsAuditModel.setActorUsername(username);
        systemEventsAuditModel.setCreatedBy(username);
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditService.createEvent(systemEventsAuditModel);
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
}
