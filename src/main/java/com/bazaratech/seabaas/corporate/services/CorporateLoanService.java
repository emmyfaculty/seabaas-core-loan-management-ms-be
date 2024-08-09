package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.account.opening.AccountOpeningClient;
import com.bazaratech.seabaas.client.account.opening.AccountOpeningRequestDto;
import com.bazaratech.seabaas.client.account.opening.AccountOpeningResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.customer.management.CustomerProfileResponseDto;
import com.bazaratech.seabaas.client.customer.management.CustomerProfileRetrieverService;
import com.bazaratech.seabaas.client.dms.CollateralDocumentsClient;
import com.bazaratech.seabaas.client.investment.InvestmentCashLockClient;
import com.bazaratech.seabaas.client.investment.InvestmentLockResponseDto;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.configs.PropConfigs;

import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.dto.request.LoanCheckerRequestDto;
import com.bazaratech.seabaas.services.LoanDisbursementService;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDraftDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperLoanRoutingDto;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.services.EmailNotificationService;
import com.bazaratech.seabaas.services.InAppNotificationService;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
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

import static com.bazaratech.seabaas.util.CommonUtil.*;

@Service
@Slf4j
public class CorporateLoanService {
    public static HashMap<String, String> tokenMap = new HashMap<>();
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepaymentScheduleRepository repaymentScheduleRepository;
    private final LoanRepository loanRepository;
    private final LoanActivityRepository loanActivityRepository;

    private final OverdraftContractRepository overdraftContractRepository;

    private final CustomerObligorLimitRepository customerObligorLimitRepository;

    private final ModelMapper modelMapper;
    private final CorporateDisbursementMethodService disbursementMethodService;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanDisbursementsRepository loanDisbursementsRepository;
    private final LoanAssetRepository loanAssetRepository;
    private final AuditLogPublisherService auditLogPublisherService;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AccountOpeningClient accountOpeningClient;
    private final InAppNotificationService inAppNotificationService;
    private final EmailNotificationService emailNotificationService;
    LocalDateTime startTime = LocalDateTime.now();
    ObjectMapper mapper = new ObjectMapper();
    private final PropConfigs propConfigs;
    private final String LOAN_TYPE_NAME = LoanTypesEnum.CORPORATE.toString();
    ProductResponseDto product = new ProductResponseDto();
    LoanActivityModel loanActivityModel = new LoanActivityModel();

    Map<String, String> loanMap = new HashMap<>();
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    ObligorLimitResponseDto obligorLimitResponseDto = new ObligorLimitResponseDto();
    private static final String CUSTOMER_CATEGORY = "Corporate";
    private final InvestmentCashLockClient investmentCashLockClient;
    private final CollateralDocumentsClient collateralDocumentsClient;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    private final CustomerProfileRetrieverService customerProfileRetrieverService;
    CommonUtil commonUtil = new CommonUtil();
    private final AccountRetrieverClient accountRetrieverClient;


    @Autowired
    public CorporateLoanService(LoanRepository loanRepository, LoanRequestRepository loanRequestRepository,
                                LoanActivityRepository loanActivityRepository,
                                EmailNotificationService emailNotificationService,
                                InAppNotificationService inAppNotificationService,
                                CustomerProfileRetrieverService customerProfileRetrieverService,
                                LoanRepaymentScheduleRepository repaymentScheduleRepository, OverdraftContractRepository overdraftContractRepository,
                                ModelMapper modelMapper, CorporateDisbursementMethodService disbursementMethodService,
                                RetrieveProductCreditFactoryDetails retrieveProductDetails, LoanDisbursementsRepository loanDisbursementsRepository, CustomerObligorLimitRepository customerObligorLimitRepository,
                                LoanDisbursementService loanDisbursementService, LoanAssetRepository loanAssetRepository,
                                AuditLogPublisherService auditLogPublisherService, SystemsAuditUtil systemsAuditUtil, AccountOpeningClient accountOpeningClient,
                                PropConfigs propConfigs, LoanRepaymentScheduleService loanRepaymentScheduleService,
                                InvestmentCashLockClient investmentCashLockClient, CollateralDocumentsClient collateralDocumentsClient,
                                AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo, AccountRetrieverClient accountRetrieverClient) {
        this.loanRepository = loanRepository;
        this.loanActivityRepository = loanActivityRepository;
        this.overdraftContractRepository = overdraftContractRepository;
        this.modelMapper = modelMapper;
        this.disbursementMethodService = disbursementMethodService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.loanDisbursementService = loanDisbursementService;
        this.loanAssetRepository = loanAssetRepository;
        this.auditLogPublisherService = auditLogPublisherService;
        this.systemsAuditUtil = systemsAuditUtil;
        this.accountOpeningClient = accountOpeningClient;
        this.propConfigs = propConfigs;
        this.loanRequestRepository = loanRequestRepository;
        this.loanDisbursementsRepository = loanDisbursementsRepository;
        this.customerObligorLimitRepository = customerObligorLimitRepository;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.repaymentScheduleRepository =repaymentScheduleRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.emailNotificationService = emailNotificationService;
        this.investmentCashLockClient = investmentCashLockClient;
        this.collateralDocumentsClient = collateralDocumentsClient;
        this.additionalFacilityDetailsRepo = additionalFacilityDetailsRepo;
        this.customerProfileRetrieverService = customerProfileRetrieverService;
        this.accountRetrieverClient =  accountRetrieverClient;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoanRequest(RequestBodyWrapperDto request) {
        mapper.registerModule(new JavaTimeModule());
        ProductResponseDto product;
        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        tokenMap.put("ACCESS_TOKEN", token);

        CustomerProfileResponseDto.CustomerProfileDto customerProfileDto = null;

        //Don't fail if customer profile not found just skip validation for now
        try {
            customerProfileDto = customerProfileRetrieverService.retrieveCustomerProfile(request.getLoan().getCustomerId());
        } catch(Exception ex) {
            log.warn("unable to retrieve customer details" + ex.getMessage());
        }

        if(customerProfileDto != null) {
            validateCustomerKYC(customerProfileDto);
        }

        //retrieving the product to validate all the product related checks before creating the loan
        try {
            product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());

            boolean isValidationSuccess = validatePortfolioLimit(product,loanRequestRepository, repaymentScheduleRepository,request.getLoan(), loanRepository);

            if (!isValidationSuccess){
                throw new BadRequestException("The booked loans exceed the portfolio limit. Please try with smaller principal amounts.");
            }
            BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY, "Bearer "+token);

            customerWithinAllowedObligorLimit(loanRepository, overdraftContractRepository,
                    customerObligorLimitRepository, request.getLoan(),obligorLimit, !request.getLoan().getLoanRequestType().equals(LoanRequestType.RESTRUCTURING));

        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
            log.info("CorporateLoanService | createLoanRequest | Exception: ", e);

            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
        }

        // validate dates & percentages specified for disbursement tranches
        validateDisbursementTranchesInputs(request);

        if (disbursementMethodService.isDisbursementDateRequired(request.getLoan().getDisburseMethod()) &&
                (request.getLoan().getDisburseDate()).compareTo(new Timestamp(System.currentTimeMillis())) < 0) {
            log.info("CorporateLoanService | createLoanRequest | Error: {} cannot be scheduled in the past!", request.getLoan().getDisburseMethod());
            throw new BadRequestException(request.getLoan().getDisburseMethod() + " cannot be scheduled in the past. Revise the disbursement dates and try again!");
        }

        //check if the loan amount is within the product minimum and maximum loan principal
        if (isPrincipalAmountWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
            //check if the loan tenor is within the product minimum and maximum loan tenor
            if (isLoanTenorWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
                LoanRequestModel loanRequestModel = modelMapper.map(request.getLoan(), LoanRequestModel.class);
                loanRequestModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(request.getLoan().getTenorPeriod())));
                loanRequestModel.setTranchedDisbursementEnabled(request.getLoan().isTranchedDisbursementEnabled());
                loanRequestModel.setTranches(request.getLoan().getDisbursementTranches());
                loanRequestModel.setSuperUser(userProfile.getIs_superuser());
                loanRequestModel.setLoanAccount(null);
                loanRequestModel.setIsLoanDraft(false);
                loanRequestModel.setEmail(mapper.writeValueAsString(request.getLoan().getEmail()));
                //loanRequestModel.setEmails(mapper.writeValueAsString(request.getLoan().getEmails()));
                loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
                loanRequestModel.setIsLoanRequest(false);
                loanRequestModel.setIsLoanRecord(false);
                loanRequestModel.setProductName(product.getResponseData().getName());
                loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
                loanRequestModel.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                loanRequestModel.setLoanId(null);
                loanRequestModel.setBaseInterestRate(request.getLoan().getBaseInterestRate() == null ? BigDecimal.ZERO : request.getLoan().getBaseInterestRate());
                loanRequestModel.setInterestRateSpread(request.getLoan().getInterestRateSpread() == null ? BigDecimal.ZERO : request.getLoan().getInterestRateSpread());
                loanRequestModel.setInterestRateType(request.getLoan().getInterestRateType() == null ? InterestRateTypeEnum.FIXED : request.getLoan().getInterestRateType());
                if (request.getLoan().getInterestRate() <= 0)
                    loanRequestModel.setInterestRate(computeLoanInterestRate(request.getLoan()));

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
                    log.info("CorporateLoanService | createLoanRequest | Disbursement option selected requires disbursement date which is not provided!");
                    throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                }

                if (!product.getResponseData().getCurrency().equalsIgnoreCase(request.getLoan().getCurrency())) {
                    log.info("CorporateLoanService | createLoanRequest | The currency of the selected product does not match the provided currency.");
                    throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                }
                if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0)
                    loanRequestModel.setMoratoriumValue(1);

                loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
                LoanRequestModel loanRequest;
                try {
                    loanRequest = loanRequestRepository.save(loanRequestModel);

                    loanResponse = getLoanResponseBodyDto(loanRequest, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

                    if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                        List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanRequest.getRequestId());
                        loanResponse.setCollaterals(collaterals);
                    }
                    if (request.getAdditionalFacilityDetails() != null){
                        AdditionalFacilityDetailsModel facilityDetailsModel = associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), loanRequest.getRequestId(), additionalFacilityDetailsRepo);
                        loanResponse.setAdditionalFacilityDetails(facilityDetailsModel);
                    }
                } catch (Exception e) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                            "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);

                    throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
                }

                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                        "", "", loanRequest.getRequestId().toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                // Generate & persist in-app notification event and send email notifications to reviewers/approvers
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.NEW_LOAN_REQUEST_EVENT,
                        false, loanRequest.getRequestId());
                emailNotificationService.sendNewLoanRequestsEmailNotification(loanRequest);
                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
            } else {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                        "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                log.error("CorporateLoanService | createLoanRequest | Loan tenor is outside the range of the product minimum and the product maximum");
                throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
            }
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request),"",startTime,"New Booking", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
            log.error("CorporateLoanService | createLoanRequest | Loan amount is outside the range of the product minimum and the product maximum");
            throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
        }
    }

    private void validateDisbursementTranchesInputs(RequestBodyWrapperDto request) {
        // checks validation of trenches disbursement inputs
        if (request.getLoan().isTranchedDisbursementEnabled() && !request.getLoan().getDisbursementTranches().isEmpty()) {
            if (request.getLoan().getDisbursementTranches() == null) {
                log.error("CorporateLoanService | createLoanRequest | Trenches Disbursement requires principal percentages and disbursement dates to be specified!");
                throw new BadRequestException("Trenches Disbursement requires principal percentages and disbursement dates to be specified!");
            }

            BigDecimal numberOfDays = CommonUtil.getTotalNumberOfDays(
                    request.getLoan().getTenorValue(),
                    request.getLoan().getTenorPeriod()
            );
            LocalDate maxLoanTenorDate = LocalDate.now().plusDays(numberOfDays.longValue());
            // throw exception if schedule date falls out of the loan tenor period
            if (request.getLoan().getDisbursementTranches().stream()
                    .filter(tranch -> !(request.getLoan().getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL) && tranch.getTranchId() == 1))
                    .anyMatch(tranch -> (tranch.getScheduledDisbursementDate() == null || tranch.getScheduledDisbursementDate().toLocalDateTime().toLocalDate().isAfter(maxLoanTenorDate)))) {
                log.error("CorporateLoanService | createLoanRequest | All disbursements dates must be within the Loan Tenor Period!");
                throw new BadRequestException("All disbursements dates must be within the Loan Tenor Period!");
            }

            // throw exception if percentages specified across all trenches does not add up-to 100%
            if (request.getLoan().getDisbursementTranches().stream().mapToInt(tranch -> tranch.getPercentage()).sum() != 100) {
                log.error("CorporateLoanService | createLoanRequest | Total percentage value of all disbursement tranches must add up-to 100%");
                throw new BadRequestException("Total percentage value of all disbursement tranches must add up-to 100%!");
            }
            // throw exception if equity amount exceeds the amouspecified for the 1st trench disbursement.
            if (request.getLoan().getEquityContribution() != null) {
                LoanDto.DisbursementTranche firstDisbursementTranche = request.getLoan().getDisbursementTranches().stream().min(Comparator.comparing(LoanDto.DisbursementTranche::getTranchId)).get();
                double firstTranchDisbursementAmount = (firstDisbursementTranche.getPercentage() / 100.00) * request.getLoan().getPrincipal().doubleValue();
                double equityContributionAmount = request.getLoan().getEquityContribution().doubleValue();
                if (firstTranchDisbursementAmount < equityContributionAmount) {
                    log.error("CorporateLoanService | createLoanRequest | Equity contribution amount cannot be more than amount specified for the 1st Trench disbursement!");
                    throw new BadRequestException("Equity contribution amount cannot be more than amount specified for the 1st Trench disbursement!");
                }
            }
        }
    }

    private List<LoanAssetModel> associateCollateralsWithLoan(List<LoanAssetModel> collaterals, UUID loanRequestId) {
        log.info("LoanService | associateCollateralsWithLoan | RequestId: {}", loanRequestId);
        List<LoanAssetModel> collateralResponse = new ArrayList<>();
        collaterals.forEach(collateral -> {
            collateral.setRequestId(loanRequestId);
            LoanAssetModel loanAssetModel = loanAssetRepository.save(collateral);
            collateralResponse.add(loanAssetModel);
        });

        return collateralResponse;
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanReview(UUID loanId) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        String token = CommonUtil.getCurrentUserToken();

        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel loanRequestModel = loanRequestRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("No loan request with loan id: " + loanId + " found"));

        LoanResponseBodyDto loanResponseBody = new LoanResponseBodyDto();

        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);

        loanRequestModel.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setLastModifiedById(userProfile.getId());

        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

        loanRequestModel.setIsLoanRequest(true);
        if (loanRequestModel.getSuperUser()) {
            LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
            checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
            checkerRequestDto.setApproverComment("Superuser approval");

            commonUtil.logLoanActivities(loanId, "INITIATED", "Corporate loan booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW",loanActivityRepository);

            loanResponseBody = initiateDisbursementAndApproval(loanRequestModel, checkerRequestDto, propConfigs, auditMetaInfoDto);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                    "","",startTime,"Approval or rejection of a request", loanMap.toString(), auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loanResponseBody.getLoanId().toString(),
                    loanResponseBody.getLoan().getPrincipal().toString(), loanResponseBody.getLoan().getProductId().toString(), loanResponseBody.getLoan().getCustomerId(), loanResponseBody.getLoan().getAcctNo(), httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
        }

        LoanRequestModel result = loanRequestRepository.save(loanRequestModel);
        BeanUtils.copyProperties(getLoanResponseBodyDto(result, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo), loanResponseBody);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                "","",startTime,"New Booking", loanMap.toString(), auditMetaInfoDto.getDebitAccountLedgers(),
                auditMetaInfoDto.getCreditAccountLedgers(), "", result.getPrincipal().toString(), result.getProductId().toString(), result.getCustomerId(), result.getAcctNo(), httpServletRequest);
        commonUtil.logLoanActivities(loanId, "INITIATED", "Corporate loan booking initiated by " + userProfile.getFirstname(), userProfile,"REVIEW", loanActivityRepository);

        emailNotificationService.sendNewLoanRequestsEmailNotification(result);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoan(UUID loanId, RequestBodyWrapperDto request) {
        mapper.registerModule(new JavaTimeModule());

        String token = CommonUtil.getCurrentUserToken();
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        tokenMap.put("ACCESS_TOKEN", token);
        LoanDto updatedLoan = request.getLoan();
        ProductResponseDto product = retrieveProductDetails.retrieveProductDetails(updatedLoan.getProductId());
        BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY, "Bearer "+token);

        customerWithinAllowedObligorLimit(loanRepository, overdraftContractRepository, customerObligorLimitRepository, request.getLoan(),obligorLimit, true);

        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
        LoanDto originalLoanDto = new LoanDto();
        Optional<LoanRequestModel> existingLoanRequestOptional = loanRequestRepository.findById(loanId);

        Optional<LoanModel> existingLoanOptional = loanRepository.findById(loanId);

        if (existingLoanOptional.isEmpty() && existingLoanRequestOptional.isEmpty()) {
            log.error("CorporateLoanService | updateLoan | Loan with Loan Id: {} not found", loanId);
            throw new NotFoundException("Loan with Loan Id: " + loanId + " not found");

        }
        LoanRequestModel existingLoanRequest = new LoanRequestModel();
        LoanModel existingLoan = new LoanModel();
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
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                    log.error("CorporateLoanService | updateLoan | Disbursement option selected requires disbursement date which is not provided!");

                    throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                }

                if (!product.getResponseData().getCurrency().equalsIgnoreCase(request.getLoan().getCurrency())) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                    log.error("CorporateLoanService | updateLoan | The currency of the selected product does not match the provided currency.");
                    throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                }
                if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                    log.error("CorporateLoanService | updateLoan | The moratorium value must be greater than 0.");

                    throw new BadRequestException("The moratorium value must be greater than 0.");
                }

                if (existingLoanRequestOptional.isPresent()) {
                    if (!existingLoanRequest.getApplicationStage().equals(LoanActivityState.APPROVED)) {
                        existingLoanRequest.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                        existingLoanRequest.setLastModifiedById(userProfile.getId());
                        existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
                        existingLoanRequest.setLoanAccount(null);
                        existingLoanRequest.setIsLoanDraft(false);
                        existingLoan.setEmail(mapper.writeValueAsString(request.getLoan().getEmail()));
                        existingLoanRequest.setProductName(product.getResponseData().getName());
                        existingLoanRequest.setLoanTypeId(product.getResponseData().getProductTypeId());
                        existingLoanRequest.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                        existingLoanRequest.setApplicationStage(LoanActivityState.IN_REVIEW);
                        existingLoanRequest.setBaseInterestRate(request.getLoan().getBaseInterestRate() == null ? BigDecimal.ZERO : request.getLoan().getBaseInterestRate());
                        existingLoanRequest.setInterestRateSpread(request.getLoan().getInterestRateSpread() == null ? BigDecimal.ZERO : request.getLoan().getInterestRateSpread());
                        existingLoanRequest.setInterestRateType(request.getLoan().getInterestRateType() == null ? InterestRateTypeEnum.FIXED : request.getLoan().getInterestRateType());
                        if (request.getLoan().getInterestRate() <= 0)
                            existingLoanRequest.setInterestRate(computeLoanInterestRate(request.getLoan()));
                    }
                    // Log changed fields
                    loanMap = getChangedFields(originalLoanDto, updatedLoan);
                    if (!loanMap.isEmpty()) {
                        existingLoanRequest.setChangedColumns(loanMap.toString());
                        log.info("LoanService | updateLoan | Changed fields: {}", loanMap);
                    }
                    loanResponse = getLoanResponseBodyDto(loanRequestRepository.save(existingLoanRequest), loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

                    if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {

                        //remove old resources
                        loanAssetRepository.findAllByRequestId(existingLoanRequest.getRequestId())
                                .forEach(loanAsset -> loanAssetRepository.deleteById(loanAsset.getId()));

                        //create new resources
                        List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanResponse.getRequestId());
                        loanResponse.setCollaterals(collaterals);
                    }
                    if (request.getAdditionalFacilityDetails() != null){
                        AdditionalFacilityDetailsModel additionalFacilityUpdate = updateAdditionalDetails(request.getAdditionalFacilityDetails(),additionalFacilityDetailsRepo,existingLoanRequest.getRequestId());
                        loanResponse.setAdditionalFacilityDetails(additionalFacilityUpdate);
                    }
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan-request", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                    commonUtil.logLoanActivities(loanId, "MODIFIED", "Corporate loan request booking updated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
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
                    loanResponse = getLoanResponseBodyDto(loanRepository.save(existingLoan),loanRequestRepository, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                            "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                    commonUtil.logLoanActivities(loanId, "MODIFIED", "Corporate loan updated by " + userProfile.getFirstname(), userProfile, "REVIEW",loanActivityRepository);
                }

                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

            } else {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                        "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                log.error("CorporateLoanService | updateLoan | Loan tenor is outside the range of the product minimum and the product maximum.");
                throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
            }
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request), mapper.writeValueAsString(existingLoanOptional.isPresent() ? existingLoan : existingLoanRequest), startTime, "update-loan", loanMap.toString(),
                    "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
            log.error("CorporateLoanService | updateLoan | Loan amount is outside the range of the product minimum and the product maximum.");

            throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
        }
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> confirmLoanAction(LoanCheckerRequestDto request) {
        mapper.registerModule(new JavaTimeModule());
        LoanRequestModel existingLoanRequest = loanRequestRepository.findByRequestIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(request.getRequestId(), LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, true)
                .orElseThrow(() -> new NotFoundException("Loan request with Application State[IN_REVIEW] and request Id:" + request.getRequestId() + " not found"));

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        String branchCode = "HQ";
        if (userProfile != null && userProfile.getBranch_code().size() >0){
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
            // Generate & persist in-app notification event and send email notifications to borrower and innitiator
            inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT,
                    false, existingLoanRequest.getRequestId());
            emailNotificationService.sendEmailNotificationOnLoanRejectionAction(existingLoanRequest);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(request),mapper.writeValueAsString(existingLoanRequest),startTime,"Rejection of a request", loanMap.toString(),
                    "", "", updatedLoanRequest.getLoanId() != null ? updatedLoanRequest.getLoanId().toString() : updatedLoanRequest.getRequestId().toString(), updatedLoanRequest.getPrincipal().toString(), updatedLoanRequest.getProductId().toString(), updatedLoanRequest.getCustomerId(), updatedLoanRequest.getAcctNo(), httpServletRequest);

            LoanResponseBodyDto responseBodyDto =  getLoanResponseBodyDto(updatedLoanRequest, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

            List<LoanAssetModel> loanAssetList =  loanAssetRepository.findAllByRequestId(updatedLoanRequest.getRequestId());

            responseBodyDto.setCollaterals(loanAssetList);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseBodyDto);
        }

        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        LoanResponseBodyDto loanResponse = initiateDisbursementAndApproval(existingLoanRequest, request, propConfigs, auditMetaInfoDto);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                mapper.writeValueAsString(loanResponse.getLoan()),mapper.writeValueAsString(existingLoanRequest),startTime,
                "Approval of a request", loanMap.toString(), auditMetaInfoDto.getDebitAccountLedgers(),
                auditMetaInfoDto.getCreditAccountLedgers(),
                loanResponse.getLoanId() != null ? loanResponse.getLoanId().toString() : loanResponse.getRequestId().toString(),
                loanResponse.getLoan().getPrincipal().toString(), loanResponse.getLoan().getProductId().toString(), loanResponse.getLoan().getCustomerId(), loanResponse.getLoan().getAcctNo(), httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

    }

    public LoanResponseBodyDto initiateDisbursementAndApproval(LoanRequestModel existingLoanRequest,
                                                               LoanCheckerRequestDto request,
                                                               PropConfigs propConfigs, AuditMetaInfoDto auditMetaInfoDto) {
        UUID requestId = existingLoanRequest.getRequestId();
        LoanResponseBodyDto loanResponse;
        LoanRequestModel updatedLoanRequest;
        Collection<LoanDisbursementModel> disbursements;

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        // check if loan disbursement is set to disbursed on SCHEDULED_DISBURSEMENT_DATE or upon approval
        try {

            if (disbursementMethodService.isDisbursementDateRequired(existingLoanRequest.getDisburseMethod()) &&
                    (existingLoanRequest.getDisburseDate()).compareTo(Timestamp.valueOf(LocalDateTime.now())) > 0) {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, token, propConfigs);
                updatedLoanRequest.setDisburseDate(Timestamp.valueOf(existingLoanRequest.getDisburseDate().toString()));
                disbursements = populateDisbursementTranches(updatedLoanRequest, existingLoanRequest.getTranches());
                updatedLoanRequest.setDisbursements(disbursements);
                loanRequestRepository.save(updatedLoanRequest);
                loanResponse = getLoanResponseBodyDto(updatedLoanRequest, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

                // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                LoanModel loan = new LoanModel();
                BeanUtils.copyProperties(updatedLoanRequest, loan);
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_EVENT,
                        true, loan.getLoanId());
                emailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction(loan);
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "review-loan", loanMap.toString(), CommonUtil.safeUUIDConverter(loan.getLoanId()), loan.getCustomerId(), loan.getAcctNo(),loan.getPrincipal().toString(),loan.getProductName(),loan.getCustomerId(),loan.getAcctNo(), httpServletRequest);
                commonUtil.logLoanActivities(requestId, "APPROVED", "Corporate loan booking reviewed by " + userProfile.getFirstname(), userProfile, "DISBURSEMENT", loanActivityRepository);

            } else if (existingLoanRequest.getDisburseMethod().equals(DisbursementMethodEnum.NO_DISBURSEMENT)) {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, token, propConfigs);
                createLoanRecordWithoutDisbursement(updatedLoanRequest);
                loanRequestRepository.save(updatedLoanRequest);
                loanResponse = getLoanResponseBodyDto(updatedLoanRequest, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

                commonUtil.logLoanActivities(requestId, "APPROVED", "Individual loan " + updatedLoanRequest.getLoanRequestType().toString() + " reviewed by " + userProfile.getFirstname(), userProfile, "DISBURSEMENT",loanActivityRepository);
            } else {
                //update the loan object and send the update loan object to "disbursementToCustomer" method. At this stage, we should persist the changes to DB until loan is fully disbursed
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, token, propConfigs);

                disbursements = populateDisbursementTranches(updatedLoanRequest, existingLoanRequest.getTranches());
                disbursements.stream().filter(tranch -> tranch.getTranchId() == 1)
                        .forEach((disbursement) -> disbursement.setScheduledDisbursementDate(LocalDateTime.now())); // update disbursement date to now()
                updatedLoanRequest.setDisbursements(disbursements);

                // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                LoanModel loan = new LoanModel();
                BeanUtils.copyProperties(updatedLoanRequest, loan);
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_EVENT,
                        true, loan.getLoanId());
                emailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction(loan);

                if (request.getApprovalStatus().equals(LoanActivityState.APPROVED))
                    loanDisbursementService.disburseLoanToCustomer(updatedLoanRequest, disbursements, loanMap, auditMetaInfoDto);

                loanResponse = getLoanResponseBodyDto(updatedLoanRequest, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

                loanResponse.setLoanMaturityDate(Timestamp.valueOf(loanMap.get("MaturityDate")));
                commonUtil.logLoanActivities(requestId, "DISBURSED", loanResponse.getLoanTypeName() + " loan approved and disbursed by " + userProfile.getFirstname(), userProfile, "PERFORMING",loanActivityRepository);
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "loan-approval-disbursement", loanMap.toString(), CommonUtil.safeUUIDConverter(loan.getLoanId()), loan.getCustomerId(), loan.getAcctNo(),loan.getPrincipal().toString(),loan.getProductName(),loan.getCustomerId(),loan.getAcctNo(), httpServletRequest);
            }

            return loanResponse;
        } catch (Exception excep) {
            log.error("Exception occurred while approving loan request id: {} ", requestId);
            LoanRequestModel loanRequestModel = loanRequestRepository.findById(requestId).get();
            loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
            loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanRequestRepository.save(loanRequestModel);

            throw new InternalErrorException("An error occurred: "+excep.getLocalizedMessage());
        }
    }

    private LoanRequestModel changeLoanObjectStatusToApproved(LoanActivityState loanActivityState, String comment, UserProfileDto user, LoanRequestModel existingLoanRequest, String accessToken, PropConfigs propConfigs) {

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

            List<LoanAssetModel> assets = loanAssetRepository.findAllByRequestId(existingLoanRequest.getRequestId());

            assets.stream()
                    .filter(LoanAssetModel::getIsCashCollateral)
                    .forEach(cashAsset -> lockInvestmentFunds(cashAsset, accessToken));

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
                log.info("CorporateLoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Request: {}", mapper.writeValueAsString(accountOpeningRequestDto));
                AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(accountOpeningRequestDto, accessToken).getBody();
                log.info("CorporateLoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Response: {}", mapper.writeValueAsString(accountOpeningResponse));
            }catch (Exception exception){
                log.error("CorporateLoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Exception: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred: "+exception.getLocalizedMessage());
            }
        }
        return existingLoanRequest;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> deleteLoan(UUID loanId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel existingLoanRequest = loanRequestRepository.findByRequestIdAndRequestStatus(loanId,RequestStatusEnum.ACTIVE)
                .stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Loan Request with loan id: " + loanId + " not found"));
        //assert existingLoanRequestOptional.isPresent();
        //LoanModel existingLoanRequest = existingLoanRequestOptional.get();
        LoanRequestModel originalLoan = existingLoanRequest;
        if (existingLoanRequest.getCreatedById().equals(userProfile.getId())) {
            existingLoanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
            existingLoanRequest.setDeleteBy(userProfile.getUsername());
            existingLoanRequest.setDeletedById(userProfile.getId());
            existingLoanRequest.setDeletedDate(getCurrentTimestamp());
            existingLoanRequest.setApplicationStage(LoanActivityState.DELETED);
            existingLoanRequest.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            existingLoanRequest.setLastModifiedById(userProfile.getId());
            existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
            existingLoanRequest.setIsLoanRequest(false);
            existingLoanRequest.setIsLoanRecord(false);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "",mapper.writeValueAsString(originalLoan),startTime,"delete-loan", loanMap.toString(),
                    "", "", loanId.toString(), existingLoanRequest.getPrincipal().toString(), existingLoanRequest.getProductId().toString(), existingLoanRequest.getCustomerId(), existingLoanRequest.getAcctNo(), httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), null);
        }else{

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "",mapper.writeValueAsString(originalLoan),startTime,"delete-loan", loanMap.toString(),
                    "", "", loanId.toString(), existingLoanRequest.getPrincipal().toString(), existingLoanRequest.getProductId().toString(), existingLoanRequest.getCustomerId(), existingLoanRequest.getAcctNo(), httpServletRequest);
            throw new BadRequestException("Deletion denied! You cannot delete a loan that you did not initiate.");
        }

    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrieveLoanByLoanId(UUID loanId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        if (loanRepository.findById(loanId).isEmpty() && loanRequestRepository.findById(loanId).isEmpty()) {
            throw new NotFoundException("Loan with loan id: " + loanId + " not found");
        }

        LoanResponseBodyDto loanResponse;
        if (loanRequestRepository.findByLoanId(loanId).stream().findAny().isPresent()) {
            loanResponse = getLoanResponseBodyDto(loanRequestRepository.findByLoanId(loanId).stream().findAny().get(), loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);
        } else {
            LoanModel loan = loanRepository.findByLoanId(loanId).get();
            loanResponse = getLoanResponseBodyDto(loan,loanRequestRepository, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);
            List<LoanRepaymentScheduleModel> repaymentSchedules = repaymentScheduleRepository.findByLoanId(loan.getLoanId());
            LoanRepaymentDto loanRepayment = formulateLoanRepaymentsDto(loan, repaymentSchedules,accountRetrieverClient);
            loanResponse.setLoanRepayments(loanRepayment);
        }

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                "", "", loanId.toString(), loanResponse.getLoan().getPrincipal().toString(), loanResponse.getLoan().getProductId().toString(), loanResponse.getLoan().getCustomerId(), loanResponse.getLoan().getAcctNo(), httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> retrieveLoanByProductId(UUID productId) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> existingLoan = loanRepository.findByProductIdAndRequestStatusOrderByDateCreatedDesc(productId, RequestStatusEnum.ACTIVE)
                .stream().map(model -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model,loanRequestRepository, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                            "", "", model.getLoanId().toString(), model.getPrincipal().toString(), model.getProductId().toString(), model.getCustomerId(), model.getAcctNo(), httpServletRequest);

                    return loanResponse;
                }).toList();

        if (existingLoan.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "","",startTime,"retrieve-by-productId", loanMap.toString(), null, null, null, "","","","",httpServletRequest);
            throw new NotFoundException("Loan with product id: " + productId + " not found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoan);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoanDraft(RequestBodyWrapperDraftDto request) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel draftLoan = toDraftEntity(request.getLoan());
        try{
            if (request.getLoan() != null && request.getLoan().getProductId() != null && request.getLoan().getProductId().toString().isEmpty()) {

                product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
                BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY,"Bearer "+token);

                RequestBodyWrapperDto requestDto = new RequestBodyWrapperDto();
                BeanUtils.copyProperties(request, requestDto);

                customerWithinAllowedObligorLimit(loanRepository, overdraftContractRepository, customerObligorLimitRepository, requestDto.getLoan(),obligorLimit, true);

                draftLoan.setProductName(product.getResponseData().getName());
            }
            draftLoan.setApplicationStage(LoanActivityState.DRAFT);

            updateGateKeeperFields(userProfile, draftLoan);

            draftLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
            draftLoan.setIsLoanDraft(true);
            draftLoan.setIsLoanRequest(true);
            draftLoan.setLoanTypeName(LoanTypesEnum.INDIVIDUAL.name());

            draftLoan.setStaff(userProfile.getIs_staff());
            draftLoan.setSuperUser(userProfile.getIs_superuser());

            LoanResponseBodyDto loanRequestResponse;
            draftLoan.setLoanAccount(null);

            LoanRequestModel draft = loanRequestRepository.save(draftLoan);
            loanRequestResponse = getLoanResponseBodyDto(draft, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

            commonUtil.logLoanActivities(draft.getRequestId(), "INITIATED", "Individual loan draft initiated  by " + userProfile.getFirstname(), userProfile, "UPDATE",loanActivityRepository);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(request),"",startTime,"New Booking-draft", loanMap.toString(),
                    "", "", draft.getRequestId().toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanRequestResponse);
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, mapper.writeValueAsString(request),"",startTime,"New Booking-draft", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId() != null ? request.getLoan().getProductId().toString():"", "", "", httpServletRequest);
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator. Error: " + e.getMessage());
        }

    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoanDraft(UUID loanId, RequestBodyWrapperDraftDto request) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Optional<LoanRequestModel> existingLoanOptional = loanRequestRepository.findByRequestIdAndRequestStatus(loanId, RequestStatusEnum.ACTIVE)
                .stream().findFirst();
        if (existingLoanOptional.isEmpty())
            throw new NotFoundException("Loan with Loan Id:" + loanId + " not found");
        LoanRequestModel existingLoan = existingLoanOptional.get();
        LoanRequestModel originalRecord = existingLoan;

        try {
            //product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
            BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY,"Bearer "+token);

            RequestBodyWrapperDto requestDto = mapper.convertValue(request,RequestBodyWrapperDto.class);

            customerWithinAllowedObligorLimit(loanRepository, overdraftContractRepository, customerObligorLimitRepository, requestDto.getLoan(),obligorLimit, true);

            LoanDto updatedLoanDto = mapper.convertValue(requestDto.getLoan(),LoanDto.class);

            // Capture the current state of the existing loan before updates
            LoanDto originalLoanDto = convertToLoanDto(existingLoan);

            LoanDraftDto updatedLoanDraft = request.getLoan();
            if (request.getLoan() != null && request.getLoan().getProductId() != null) {
                product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());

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
            existingLoan.setStaff(userProfile.getIs_staff());
            existingLoan.setEmail(mapper.writeValueAsString(request.getLoan().getEmail()));
            //existingLoan.setEmails(mapper.writeValueAsString(request.getLoan().getEmails()));
            existingLoan.setSuperUser(userProfile.getIs_superuser());

            existingLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
            existingLoan.setIsLoanDraft(true);
            existingLoan.setIsLoanRequest(true);

            LoanResponseBodyDto loanResponse;

            existingLoan.setLoanAccount(null);

            // Log changed fields
            loanMap = getChangedFields(originalLoanDto, updatedLoanDto);
            if (!loanMap.isEmpty()) {
                existingLoan.setChangedColumns(loanMap.toString());
                log.info("LoanService | updateLoan | Changed fields: {}", loanMap);
            }
            LoanRequestModel draft = loanRequestRepository.save(existingLoan);
            loanResponse = getLoanResponseBodyDto(draft, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

            commonUtil.logLoanActivities(draft.getRequestId(), "MODIFIED", "Individual loan draft updated by " + userProfile.getFirstname(), userProfile,"REVIEW", loanActivityRepository);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(request),mapper.writeValueAsString(originalRecord),startTime,"update-loan-draft", loanMap.toString(),
                    "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "",mapper.writeValueAsString(originalRecord),startTime,"update-loan-draft", loanMap.toString(),
                    "", "", existingLoan.getRequestId().toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId() != null ? request.getLoan().getProductId().toString():"", request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
            log.info("LoanService | updateLoanDraft | Exception: " + e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Please contact the system administrator: " + e.getLocalizedMessage());
        }
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> fetchAllLoanDrafts() {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> existingLoanDraft = loanRepository.findByIsLoanDraftAndRequestStatus(true, RequestStatusEnum.ACTIVE).stream()
                .map(loanDraft -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(loanDraft,loanRequestRepository, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);
                    try {
                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "",mapper.writeValueAsString(loanDraft),startTime,"View-drafts", loanMap.toString(),
                                "", "", loanDraft.getLoanId().toString(), loanDraft.getPrincipal().toString(), loanDraft.getProductId().toString(), loanDraft.getCustomerId(), loanDraft.getAcctNo(), httpServletRequest);
                    } catch (JsonProcessingException e) {
                        log.error("LoanService | fetchAllLoanDrafts | Exception: {}", e.getLocalizedMessage());
                    }

                    return loanResponse;
                }).collect(Collectors.toList());
        if (existingLoanDraft.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "","",startTime,"View-drafts", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("No loan draft found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoanDraft);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> filterLoans(UUID loanId, UUID product) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> loanList = loanRepository.findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(product, loanId, RequestStatusEnum.ACTIVE)
                .stream()
                .map(loan -> getLoanResponseBodyDto(loan,loanRequestRepository,loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo))
                .toList();
        if (loanList.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                    "", "", loanId.toString(), "", "", "", "", httpServletRequest);
            throw new NotFoundException("There are no loans for the productId or loanId provided");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                "", "", loanId.toString(), "", "", "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanList);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoans(Pageable pageable, Boolean isLoanRecord) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loanBody;
        if (isLoanRecord)
            loanBody = loanRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                    .map(loan -> getLoanResponseBodyDto(loan,loanRequestRepository,loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo));
        else
            loanBody = loanRequestRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                    .map(loan -> getLoanResponseBodyDto(mapper.convertValue(loan,LoanModel.class),loanRequestRepository,loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo));
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> findLoanDraftByUserId(UUID userId) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(userId, LoanActivityState.DRAFT, RequestStatusEnum.ACTIVE)
                .stream().map(loan -> getLoanResponseBodyDto(loan,loanRequestRepository,loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo)).toList();
        if (loans.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("No loan drafts for user: " + userId + " found");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> listAllPendingLoans(Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loans = loanRepository.findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, pageable)
                .map(loan -> getLoanResponseBodyDto(loan,loanRequestRepository,loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo));

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> filterByLoanStatus(LoanActivityState loanStatus, Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loanBody = loanRepository.findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(loanStatus, RequestStatusEnum.ACTIVE, true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(model,loanRequestRepository, loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                            "", "", "", "", "", "", "", httpServletRequest);

                    return loanResponse;
                });
        if (loanBody.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);

            throw new NotFoundException("No loan record(s) with status: " + loanStatus + " found");
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanActivityState>> fetchAllLoanStatuses() {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"list-all-pending-loans", loanMap.toString(), null, null, null, "","","","",httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), Arrays.asList(LoanActivityState.values()));
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchActiveLoansTiedToAnAccountNumber(String accountNumber, Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());


        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        //Fetch Active loans tied to a customer account number
        List<LoanStatus> loanStatuses = List.of(LoanStatus.APPROVED, LoanStatus.DISBURSED);
        List<LoanActivityState> loanActivityStates = List.of(LoanActivityState.APPROVED, LoanActivityState.NON_PERFORMING, LoanActivityState.PERFORMING);

        Page<LoanModel> loanModels = loanRepository.findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(accountNumber,
                loanStatuses, RequestStatusEnum.ACTIVE, loanActivityStates, pageable);

        Page<LoanResponseBodyDto> loanDtoPage = loanModels.map(model -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(CommonUtil.convertModelToDto(model));
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setRequestId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                    "", "", model.getLoanId().toString(), model.getPrincipal().toString(), model.getProductId().toString(), model.getCustomerId(), model.getAcctNo(), httpServletRequest);

            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }


    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchLoansTiedToACustomerId(String customerId, Pageable pageable,
                                                                                         LoanFetchType fetchType) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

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

            LoanRepaymentDto loanRepaymentDto = formulateLoanRepaymentsDto(model, repaymentSchedules, accountRetrieverClient);

            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(CommonUtil.convertModelToDto(model));
            loanResponse.setLoanRepayments(loanRepaymentDto);
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());
            loanResponse.setDisbursedDate(model.getDisburseDate());
            loanResponse.setCreatedOn(model.getDateCreated());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "","",startTime,"View", loanMap.toString(),
                    "", "", model.getLoanId().toString(), model.getPrincipal().toString(), model.getProductId().toString(), model.getCustomerId(), model.getAcctNo(), httpServletRequest);

            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    public ResponseBodyWrapperDto<List<LoanSuggestionDto>> fetchLoanSuggestionByLoanAccountOrAccountNumber(String loanAccountOrAccountNumber, Boolean isLoanRecord) {
        mapper.registerModule(new JavaTimeModule());
        List<LoanSuggestionDto> loanSuggestions;
        if (isLoanRecord)
            loanSuggestions = loanRepository.findAllByAcctNoOrLoanAccount(loanAccountOrAccountNumber.trim().toLowerCase());
        else
            loanSuggestions = loanRequestRepository.findAllByAcctNoOrLoanAccount(loanAccountOrAccountNumber.trim().toLowerCase());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanSuggestions);
    }

    public Optional<LoanModel> getLoanByLoanIdIfPresent(UUID loanId) {
        return loanRepository.findByLoanId(loanId);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> routingLoans(RequestBodyWrapperLoanRoutingDto request, UUID loanId) {
        mapper.registerModule(new JavaTimeModule());
        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

        String branch = "HQ";
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        if (userProfile != null && userProfile.getBranch_code().size() > 0){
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

        LoanResponseBodyDto loanResponse = getLoanResponseBodyDto(reroutedLoan, loanRequestRepository,loanAssetRepository, collateralDocumentsClient,additionalFacilityDetailsRepo);

        try {
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(request),mapper.writeValueAsString(existingLoan),startTime,"routing-loans", loanMap.toString(),
                    "", "", loanId.toString(), existingLoan.getPrincipal().toString(), existingLoan.getProductId().toString(), existingLoan.getCustomerId(), existingLoan.getAcctNo(), httpServletRequest);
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
        loanActivityModel.setAction("REJECTED");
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
        return isBetween(updatedLoan.getPrincipal(), productModel.getMinLoanPrincipal(), productModel.getMaxLoanPrincipal());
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
    private LoanDto convertToLoanDto(LoanRequestModel loanRequestModel) {
        // Convert LoanRequestModel to LoanDto
        LoanDto loanDto = new LoanDto();
        BeanUtils.copyProperties(loanRequestModel, loanDto);
        return loanDto;
    }

    private LoanDto convertToLoanDto(LoanModel loanModel) {
        // Convert LoanModel to LoanDto
        LoanDto loanDto = new LoanDto();
        BeanUtils.copyProperties(loanModel, loanDto);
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
    private void createLoanRecordWithoutDisbursement(LoanRequestModel loanRequest) {
        LoanModel loanModel = new LoanModel();
        BeanUtils.copyProperties(loanRequest, loanModel);
        loanModel.setStatus(LoanStatus.DISBURSED);
        loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        loanModel.setApplicationStage(LoanActivityState.PERFORMING);
        loanModel.setIsLoanRecord(true);
        LoanModel createdLoan = loanRepository.save(loanModel);
        generateRepaymentSchedule(createdLoan.getLoanId());

        loanRequest.setLoanId(loanModel.getLoanId());
        loanRequest.setLoanMaturityDate(loanModel.getLoanMaturityDate());
    }

    @Async
    protected void generateRepaymentSchedule(UUID loanId) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, false, false, false);
    }

    private void lockInvestmentFunds(LoanAssetModel cashAsset, String accessToken) {
        try {
            log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InvestmentLockFunds");

            InvestmentLockResponseDto responseDto = investmentCashLockClient
                    .investmentCashLock(cashAsset.getCashInvestmentBookingId(), String.format("Bearer %s", accessToken))
                    .getBody();

            log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InvestmentLockFunds | Response: {}",
                    mapper.writeValueAsString(responseDto));

            if (responseDto != null && !responseDto.isSucceeded()) {
                throw new InternalErrorException("Error: Unable to put lock on investment account." + responseDto.getMessage());
            }

        } catch (Exception exception) {
            log.error("LoanService | confirmAction | changeLoanObjectStatusToApproved | InvestmentLockFunds | Exception: {}",
                    exception.getLocalizedMessage());

            throw new InternalErrorException("Error occurred: " + exception.getLocalizedMessage());
        }
    }
}
