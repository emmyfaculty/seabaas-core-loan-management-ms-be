package co.peerless.seabaas.services;

import ch.qos.logback.core.model.processor.ProcessorException;
import co.peerless.seabaas.client.account.opening.AccountOpeningClient;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningResponseDto;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.customer.management.CustomerManagementClient;
import co.peerless.seabaas.client.customer.management.CustomerProfileResponseDto;
import co.peerless.seabaas.client.customer.management.ProfileDto;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserByDaoCodeService;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.mapper.LoanUploadMapper;
import co.peerless.seabaas.dto.request.ChargeRequestDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.DayCountConvention;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.InsufficientFundsException;
import co.peerless.seabaas.exceptions.ObligorLimitException;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.repository.lms.BulkLoanRequestRepository;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.TokenContextHolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static co.peerless.seabaas.services.LoanService.ACTIVE;
import static co.peerless.seabaas.services.LoanService.APPROVED;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_MONTH;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_WEEK;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_YEAR;
import static co.peerless.seabaas.util.CommonUtil.HOURS_IN_DAY;
import static co.peerless.seabaas.util.CommonUtil.getActualMonthAverageDays;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
public class BulkLoanProcessorAsync {

    @Autowired
    private LoggerUtil log;

    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final SystemUserAuthenticationService systemUserAuthenticationService;
    private final CamsService camsService;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;
    private final ChargeUtilityService chargeUtilityService;
    private final ObjectMapper objectMapper;
    private final CommonUtil commonUtil;
    private final ModelMapper modelMapper;
    private final ChargeService chargeService;
    private final BulkLoanRequestRepository bulkLoanRequestRepository;
    private final BulkLoanSummaryRepository bulkLoanSummaryRepository;
    private final CustomerManagementClient customerManagementClient;
    private final LoanRepository loanRepository;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanUploadRepaymentScheduleService loanUploadRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final AccountOpeningClient accountOpeningClient;
    private final PropConfigs propConfigs;
    private final LoanUploadMapper loanUploadMapper;
    private final InAppNotificationService inAppNotificationService;
    private final EmailNotificationService emailNotificationService;
    private final RetrieveUserByDaoCodeService retrieveUserByDaoCodeService;


    public BulkLoanProcessorAsync(RetrieveUserDetailsService retrieveUserDetailsService,
                                  SystemUserAuthenticationService systemUserAuthenticationService,
                                  CamsService camsService,
                                  RetrieveProductCreditFactoryDetails retrieveProductDetails,
                                  ChargeUtilityService chargeUtilityService,
                                  ObjectMapper objectMapper, CommonUtil commonUtil,
                                  ModelMapper modelMapper, ChargeService chargeService,
                                  BulkLoanRequestRepository bulkLoanRequestRepository,
                                  BulkLoanSummaryRepository bulkLoanSummaryRepository,
                                  CustomerManagementClient customerManagementClient,
                                  LoanRepository loanRepository, LoanDisbursementService loanDisbursementService,
                                  LoanUploadRepaymentScheduleService loanUploadRepaymentScheduleService,
                                  LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                  AccountOpeningClient accountOpeningClient,
                                  PropConfigs propConfigs,
                                  LoanUploadMapper loanUploadMapper,
                                  InAppNotificationService inAppNotificationService,
                                  EmailNotificationService emailNotificationService, RetrieveUserByDaoCodeService retrieveUserByDaoCodeService) {
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
        this.camsService = camsService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.chargeUtilityService = chargeUtilityService;
        this.objectMapper = objectMapper;
        this.commonUtil = commonUtil;
        this.modelMapper = modelMapper;
        this.chargeService = chargeService;
        this.bulkLoanRequestRepository = bulkLoanRequestRepository;
        this.bulkLoanSummaryRepository = bulkLoanSummaryRepository;
        this.customerManagementClient = customerManagementClient;
        this.loanRepository = loanRepository;
        this.loanDisbursementService = loanDisbursementService;
        this.loanUploadRepaymentScheduleService = loanUploadRepaymentScheduleService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.accountOpeningClient = accountOpeningClient;
        this.propConfigs = propConfigs;
        this.loanUploadMapper = loanUploadMapper;
        this.inAppNotificationService = inAppNotificationService;
        this.emailNotificationService = emailNotificationService;
        this.retrieveUserByDaoCodeService = retrieveUserByDaoCodeService;
    }

    /**
     * Process bulk loan requests directly from BulkLoanRequestModel - bypasses LoanUploadModel.
     * This method validates and enriches bulk loan request records asynchronously.
     *
     * @param bulkLoanRequests List of BulkLoanRequestModel records to process
     */
    @Async
    public void processBulkLoanRequestsAsync(List<BulkLoanRequestModel> bulkLoanRequests, UserProfileDto initiatingUserProfile) {
        String batchId = null; // Declare outside try block for catch block access

        try {
            if (bulkLoanRequests == null || bulkLoanRequests.isEmpty()) {
                log.info("No bulk loan requests provided for async processing");
                return;
            }

            log.info("Starting async processing of {} bulk loan requests directly", bulkLoanRequests.size());

            List<BulkLoanRequestModel> pendingRequests = bulkLoanRequests.stream()
                    .filter(loan -> loan != null && "PENDING".equals(loan.getStatus().name()))
                    .toList();

            if (pendingRequests.isEmpty()) {
                log.info("No pending bulk loan requests to process. All {} requests were either successful, failed, or already processed.", bulkLoanRequests.size());
                return;
            }

            log.info("Processing {} pending bulk loan requests asynchronously (filtered from {} total requests)",
                    pendingRequests.size(), bulkLoanRequests.size());

            // Get batch ID early for error handling
            batchId = pendingRequests.stream()
                    .filter(req -> req.getBatchId() != null)
                    .map(BulkLoanRequestModel::getBatchId)
                    .findFirst()
                    .orElse(null);

            // Get system user token and set in thread-local context for reuse throughout processing
            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            TokenContextHolder.setSystemToken(accessToken);
            log.info("System user token retrieved and set in context for bulk loan processing");

            DecodeDto decodeDto = new DecodeDto();
            decodeDto.setToken(accessToken);
            UserProfileDto userProfile = resolveInitiatingUserProfile(initiatingUserProfile, decodeDto, accessToken);
            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }

            processBulkLoanRequests(new ArrayList<>(pendingRequests), decodeDto, userProfile, businessData.getDate());

            log.info("Completed async processing of {} pending bulk loan requests", pendingRequests.size());
        } catch (Exception e) {
            log.error("Error processing bulk loan requests asynchronously: {}", e.getMessage(), e);
        } finally {
            if (batchId != null) {
                updateBulkLoanSummaryWithCounts(batchId);
            }
            // CRITICAL: Clear token context to prevent memory leaks in thread pool
            TokenContextHolder.clear();
            log.debug("Token context cleared after bulk loan processing");
        }
    }

    private UserProfileDto resolveInitiatingUserProfile(UserProfileDto initiatingUserProfile,
                                                        DecodeDto decodeDto,
                                                        String accessToken) {
        if (initiatingUserProfile != null) {
            log.info("Using initiating user profile for bulk loan processing: userId={}", initiatingUserProfile.getId());
            return initiatingUserProfile;
        }

        log.warn("Initiating user profile not provided for bulk loan processing. Falling back to system user profile.");
        return retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, accessToken);
    }

    /**
     * Process bulk loan requests directly - validates and enriches each BulkLoanRequestModel.
     */
    private void processBulkLoanRequests(List<BulkLoanRequestModel> bulkLoanRequests,
                                         DecodeDto decodeDto,
                                         UserProfileDto userProfile,
                                         String businessDate) {
        for (BulkLoanRequestModel bulkLoan : bulkLoanRequests) {
            List<String> errors = new ArrayList<>();
            try {
                AccountRetrieverResponseDto.AccountValue accountValue = null;
                // Step 1: Fetch account details first to populate customer ID
                if (bulkLoan.getAcctNo() != null) {
                    try {
                        AccountRetrieverResponseDto accountRetrieverResponseDto = commonUtil.fetchAccountDetails(bulkLoan.getAcctNo());
                        accountValue = accountRetrieverResponseDto.getValue();
                        // Populate customer ID from account
                        if (accountValue.getCustomerId() != null && !accountValue.getCustomerId().trim().isEmpty()) {
                            bulkLoan.setCustomerId(accountValue.getCustomerId());
                            log.info("Customer ID populated from account: Customer ID = {}, Account No = {}", bulkLoan.getCustomerId(), bulkLoan.getAcctNo());
                        } else {
                            errors.add("Customer ID not found in account details for Account No: " + bulkLoan.getAcctNo());
                        }
                        if (accountValue.getAccountName() != null && !accountValue.getAccountName().trim().isEmpty() && bulkLoan.getLoanTypeName().equalsIgnoreCase("CORPORATE")) {
                            bulkLoan.setCustomerName(accountValue.getAccountName());
                            log.info("Customer ID populated from account: Customer ID = {}, Account No = {}", bulkLoan.getCustomerId(), bulkLoan.getAcctNo());
                        }
                        if (accountValue.getCurrencyCode() == null) {
                            errors.add("Currency on " + bulkLoan.getAcctNo() + " is empty");
                        }
                        if (!accountValue.getAccountGroup().equalsIgnoreCase(bulkLoan.getLoanTypeName())) {
                            errors.add(String.format("Account number Group (%s) does not match the specified loan type (%s) ", accountValue.getAccountGroup(), bulkLoan.getLoanTypeName()));
                        }
                        bulkLoan.setCustomerBranch(CommonUtil.resolveBranchCodeFromAccount(
                                bulkLoan.getAcctNo(), accountValue, commonUtil, log));

                        bulkLoan.setBvn(accountValue.getBvn());
                        bulkLoan.setAccountId(accountValue.getAccountUUID());
                    } catch (Exception e) {
                        log.error("Error retrieving account details for Account No {}: {}", bulkLoan.getAcctNo(), e.getMessage());
                        errors.add("Invalid account number");
                    }
                } else {
                    errors.add("Account number is required");
                }

                log.info("Processing bulk loan request: Customer ID = {}, Account No = {}", bulkLoan.getCustomerId(), bulkLoan.getAcctNo());

                // Step 2: Get and validate product info
//                to do check id the product is active or or loan product, validate that is a coporate customer and the product is for corporate only before fetching the product details
                ProductResponseDto product = validateRequestAndFetchProductDetails(accountValue, bulkLoan.getProductCode(), errors);
                LoanDto loanDto = null;
                if (product != null && product.getResponseData() != null) {
                    if (!product.getResponseData().getProductTypeName().equalsIgnoreCase(bulkLoan.getLoanTypeName())) {
                        errors.add(String.format("Product type (%s) does not match the specified loan type (%s) ", product.getResponseData().getProductTypeName(), bulkLoan.getLoanTypeName()));
                    }
                    // Step 3: Validate using LoanDto for validation checks
                    loanDto = mapBulkLoanRequestToLoanDto(bulkLoan, product);
                    validateInterestRate(loanDto.getInterestRate(), product, product.getResponseData().getId(), errors);
                    validatePrincipalAmount(loanDto, product, errors);

                    bulkLoan.setProductId(product.getResponseData().getId());
                    bulkLoan.setProductTypeName(product.getResponseData().getProductTypeName());
                    bulkLoan.setProductCategoryName(product.getResponseData().getProductCategoryName());
                    bulkLoan.setProductName(product.getResponseData().getName());

                    setPenaltyOnLoan(product.getResponseData(), loanDto);

                    try {
                        if (LoanRequestType.BOOKING.equals(loanDto.getLoanRequestType())
                                && !commonUtil.isInternalAccount(loanDto.getAcctNo(), loanDto.getDisbursementAccountSource())) {
                            validateObligorLimitNew(loanDto, decodeDto.getToken(), true);
                        }
                    } catch (Exception exception) {
                        errors.add(exception.getMessage());
                        log.info("");

                    }

                    boolean isValidationSuccess = commonUtil.validatePortfolio(product, loanDto, false);

                    if (!isValidationSuccess) {
                        throw new BadRequestException("The booked loans exceed the portfolio limit. Please try with smaller principal amounts.");
                    }

                    if (!isLoanTenorWithinProductMinAndMax(loanDto, product)) {
                        errors.add("Loan tenor is outside the allowed product tenure range");
                    }
                }

                // Step 4: Validate customer KYC profile (now that we have customer ID)
                CustomerProfileResponseDto.CustomerProfileDto customerProfileResponseDto = null;
                if(bulkLoan.getCustomerId() != null && !bulkLoan.getCustomerId().isEmpty()) {
                    customerProfileResponseDto   = validateAndEnrichCustomerProfile(bulkLoan, errors, decodeDto.getToken());
                }

                // validate that accountNumber, disburse account and repayment account all belong to the same customer
                validateAccountsBelongToSameCustomer(bulkLoan, accountValue, errors);

                if (bulkLoan.getRelationshipOfficerCode() != null && !bulkLoan.getRelationshipOfficerCode().trim().isEmpty()) {
                    try {
                        // Get system user token for auth service call
                        String accessToken = systemUserAuthenticationService.getSystemUserToken();

                        // Fetch user details by DAO code
                        UserProfileDto doaDetail = retrieveUserByDaoCodeService.getUserByDaoCode(bulkLoan.getRelationshipOfficerCode(), accessToken);

                        // Set relationship officer details
                        if (doaDetail != null) {
                            bulkLoan.setRelationshipOfficerCode(bulkLoan.getRelationshipOfficerCode().trim());
                            bulkLoan.setRelationshipOfficer(bulkLoan.getRelationshipOfficerCode().trim());
                            bulkLoan.setRelationshipOfficerBranch(String.valueOf(doaDetail.getBranch()));
                            bulkLoan.setRelationshipOfficerName(
                                    String.format("%s %s", doaDetail.getFirstname(), doaDetail.getLastname())
                            );
                            bulkLoan.setRelationshipOfficerEmail(doaDetail.getEmail());
                            log.info("Successfully fetched relationship officer details for DAO code: {}", bulkLoan.getRelationshipOfficerCode());
                        } else {
                            errors.add("No user found for DAO code: " + bulkLoan.getRelationshipOfficerCode());
                            log.warn("No user found for DAO code: {}", bulkLoan.getRelationshipOfficerCode());
                        }
                    } catch (Exception e) {
                        log.error("Error fetching relationship officer details for DAO code {}: {}", bulkLoan.getRelationshipOfficerCode(), e.getMessage());
                        // Set DAO code anyway but leave other fields empty - validation will catch it
                        errors.add("Invalid relationship officer daoCode " + bulkLoan.getRelationshipOfficerCode());
                    }
                }

                String customerCategory = resolveCustomerCategory(bulkLoan, customerProfileResponseDto);
                bulkLoan.setCustomerCategory(customerCategory);
                if (!errors.isEmpty()) {
                    log.error("Errors found for Customer ID {}: {}", bulkLoan.getCustomerId(), String.join("; ", errors));
                    bulkLoan.setFailureReason(String.join("; ", errors));
                    bulkLoan.setStatus(LoanStatus.FAILED);
                    bulkLoanRequestRepository.save(bulkLoan);
                } else {
                    log.info("Product validation successful for Customer ID {}: Product Code = {}", bulkLoan.getCustomerId(), bulkLoan.getProductCode());

                    // Enrich bulk loan request with product details
                    setBulkLoanPenalty(product.getResponseData(), bulkLoan);
                    bulkLoan.setStatus(LoanStatus.SUCCESSFUL);
                    bulkLoan.setApplicationStage(LoanActivityState.INITIATED);
                    bulkLoan.setPreviousPrincipal(bulkLoan.getPrincipal());
                    bulkLoan.setIsSlab(false);
                    bulkLoan.setIsInsiderLoan(false);
                    bulkLoan.setInterestValueEffectiveDate(InterestValueEffectiveDateEnum.ON_APPROVAL);
                    bulkLoan.setInterestRateType(InterestRateTypeEnum.FIXED);
                    bulkLoan.setLoanTypeId(product.getResponseData().getProductTypeId());
                    bulkLoan.setIsLoanRecord(false);
                    bulkLoan.setIsLoanRequest(false);
                    bulkLoan.setIsLoanDraft(false);

                    // Set grace period requirement based on product configuration
                    if (product.getResponseData().getChargeAndTaxResponse() != null
                            && product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue() > 0) {
                        bulkLoan.setIsGraceReq(true);
                        bulkLoan.setGracePeriod(product.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure());
                        bulkLoan.setGraceValue(product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue());
                    } else {
                        bulkLoan.setIsGraceReq(false);
                    }

                    bulkLoan.setSuperUser(true);
                    bulkLoan.setStaff(false);
                    bulkLoan.setCurrency(product.getResponseData().getCurrency());
                    bulkLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
                    bulkLoan.setRepaymentChannel("Direct Debit");
                    bulkLoan.setNotificationChannel("Email");
                    bulkLoan.setBaseInterestRate(BigDecimal.ZERO);
                    bulkLoan.setInterestRateSpread(BigDecimal.ZERO);
                    bulkLoan.setDisburseAmount(bulkLoan.getPrincipal());
                    bulkLoan.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));

                    bulkLoanRequestRepository.save(bulkLoan);

                    log.info("Successfully updated bulk loan request for Customer ID {}: Bulk Loan Request ID = {}", bulkLoan.getCustomerId(), bulkLoan.getRequestId());
                }
            } catch (Exception exception) {
                log.error("Unexpected error processing bulk loan request for Customer ID {}: {}", bulkLoan.getCustomerId(), exception.getMessage(), exception);
                errors.add(exception.getMessage());
                bulkLoan.setFailureReason(String.join("; ", errors));
                bulkLoan.setStatus(LoanStatus.FAILED);
                bulkLoanRequestRepository.save(bulkLoan);
            }
        }
    }

    /**
     * Maps BulkLoanRequestModel to LoanDto for validation purposes.
     */
    private LoanDto mapBulkLoanRequestToLoanDto(BulkLoanRequestModel bulkLoan, ProductResponseDto product) {
        LoanDto loanDto = new LoanDto();

        loanDto.setCustomerId(bulkLoan.getCustomerId());
        loanDto.setAcctNo(bulkLoan.getAcctNo());
        loanDto.setPrincipal(bulkLoan.getPrincipal());
        loanDto.setInterestRate(bulkLoan.getInterestRate());
        loanDto.setTenorValue(bulkLoan.getTenorValue());
        loanDto.setTenorPeriod(bulkLoan.getTenorPeriod());

        if (product != null && product.getResponseData() != null) {
            loanDto.setProductId(product.getResponseData().getId());
            loanDto.setProductType(product.getResponseData().getProductTypeId());
        } else if (bulkLoan.getProductId() != null) {
            loanDto.setProductId(bulkLoan.getProductId());
        }

        loanDto.setPreviousPrincipal(bulkLoan.getPrincipal());
        loanDto.setLoanPurpose(bulkLoan.getLoanPurpose());
        loanDto.setDisburseAcct(bulkLoan.getDisburseAcct());
        loanDto.setRepaymentAcct(bulkLoan.getRepaymentAcct());
        loanDto.setRepaymentStartDate(bulkLoan.getRepaymentStartDate());
        loanDto.setRepaymentFrequency(bulkLoan.getRepaymentFrequency());
        loanDto.setRepaymentPattern(LoanRepaymentPattern.valueOf(bulkLoan.getRepaymentPattern()));
        loanDto.setDisburseMethod(bulkLoan.getDisburseMethod());
        loanDto.setDisbursementAccountSource(bulkLoan.getDisbursementAccountSource());
        loanDto.setRepaymentSource(bulkLoan.getRepaymentSource());
        loanDto.setInterestAccrualOption(bulkLoan.getInterestAccrualOption());
        loanDto.setRelationshipOfficer(bulkLoan.getRelationshipOfficer());
        loanDto.setRelationshipOfficerName(bulkLoan.getRelationshipOfficerName());
        loanDto.setRelationshipOfficerEmail(bulkLoan.getRelationshipOfficerEmail());
        loanDto.setIsMoratoriumReq(bulkLoan.getIsMoratoriumReq());
        loanDto.setMoratoriumValue(bulkLoan.getMoratoriumValue());
        loanDto.setMoratoriumPeriod(bulkLoan.getMoratoriumPeriod());
        loanDto.setMoratoriumDuration(bulkLoan.getMoratoriumDuration());
        loanDto.setEquityContribution(bulkLoan.getEquityContribution());
        loanDto.setLoanRequestType(LoanRequestType.BOOKING);
        loanDto.setInitiateDisbursement(true);
        loanDto.setIsDisburseNotificationReq(bulkLoan.getIsDisburseNotificationReq() != null ? bulkLoan.getIsDisburseNotificationReq() : false);

        return loanDto;
    }

    /**
     * Process bulk loan review asynchronously - updates the status to PENDING_APPROVAL for all VALIDATED loans in the batch.
     * If the user is a super user, auto-approves the loans after review.
     *
     * @param batchId        The batch ID to review
     * @param comment        Optional reviewer comment
     * @param reviewer       Full name of the reviewer
     * @param reviewerBranch Branch of the reviewer
     * @param reviewedById   UUID of the reviewer
     * @param isSuperUser    Whether the user is a super user (triggers auto-approve)
     */
    @Async
    public void processBulkLoanReviewAsync(String batchId, String comment, UserProfileDto reviewerProfile, boolean isSuperUser) {
        try {
            log.info("Starting async bulk loan review for batchId: {}, isSuperUser: {}", batchId, isSuperUser);

            String reviewer = formatUserFullName(reviewerProfile);
            String reviewerBranch = reviewerProfile != null ? reviewerProfile.getBranch() : null;
            UUID reviewedById = reviewerProfile != null ? reviewerProfile.getId() : null;

            List<BulkLoanRequestModel> bulkLoanRequests = bulkLoanRequestRepository.findByBatchIdAndStatus(batchId, LoanStatus.SUCCESSFUL);

            if (bulkLoanRequests.isEmpty()) {
                log.info("No validated bulk loan requests found for batchId: {}", batchId);
                return;
            }

            Timestamp now = Timestamp.valueOf(LocalDateTime.now());
            String trimmedComment = (comment != null && !comment.trim().isEmpty()) ? comment.trim() : null;

            bulkLoanRequests.forEach(bulkLoanRequest -> {
                bulkLoanRequest.setStatus(LoanStatus.PENDING_APPROVAL);
                bulkLoanRequest.setReviewer(reviewer);
                bulkLoanRequest.setReviewerBranch(reviewerBranch);
                bulkLoanRequest.setReviewedById(reviewedById);
                bulkLoanRequest.setReviewedDate(now);
                if (trimmedComment != null) {
                    bulkLoanRequest.setReviewerComment(trimmedComment);
                }
                bulkLoanRequest.setLastModifiedDate(now);
            });

            bulkLoanRequestRepository.saveAll(bulkLoanRequests);
            log.info("Successfully reviewed {} bulk loan requests for batchId: {}", bulkLoanRequests.size(), batchId);

            bulkLoanSummaryRepository.findByBatchId(batchId).ifPresent(summary -> {
                summary.setStatus(BulkUploadStatus.PENDING_APPROVAL.name());
                summary.setReviewedBy(reviewer);
                summary.setReviewerBranch(reviewerBranch);
                summary.setReviewedById(reviewedById);
                summary.setReviewedDate(now);
                summary.setDateUpdated(now);
                bulkLoanSummaryRepository.save(summary);
                log.info("Updated bulk upload summary status to PENDING_APPROVAL for batchId: {}", batchId);
            });

            if (isSuperUser) {
                log.info("Super user detected - initiating auto-approve for batchId: {}", batchId);
                autoApproveBulkLoans(batchId, trimmedComment, reviewerProfile);
            }

            log.info("Async bulk loan review completed for batchId: {}", batchId);
        } catch (Exception e) {
            log.error("Error processing async bulk loan review for batchId {}: {}", batchId, e.getMessage(), e);
        }
    }

    /**
     * Auto-approve bulk loans for super users after review.
     */
    private void autoApproveBulkLoans(String batchId, String comment, UserProfileDto approverProfile) {
        try {
            // Get system user token for approval
            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            TokenContextHolder.setSystemToken(accessToken);

            UserProfileDto userProfile = approverProfile;
            if (userProfile == null) {
                DecodeDto decodeDto = new DecodeDto();
                decodeDto.setToken(accessToken);
                userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, accessToken);
                log.warn("Approver profile not provided for auto-approve. Falling back to system user profile.");
            }

            final String reviewerName = formatUserFullName(userProfile);
            final UUID reviewerId = userProfile.getId();

            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                log.error("Error retrieving business date for auto-approve");
                return;
            }
            LocalDate businessDate = LocalDate.parse(businessData.getDate());

            // Get loans in PENDING_APPROVAL status
            List<BulkLoanRequestModel> loansToApprove = bulkLoanRequestRepository.findByBatchIdAndStatus(batchId, LoanStatus.PENDING_APPROVAL);

            int approvedCount = 0;
            int failedCount = 0;

            for (BulkLoanRequestModel bulkLoanRequest : loansToApprove) {
                try {
                    processBulkLoanApproval(bulkLoanRequest, userProfile, comment, businessDate);
                    approvedCount++;
                    log.info("Auto-approved bulk loan request: {}", bulkLoanRequest.getRequestId());
                } catch (Exception e) {
                    failedCount++;
                    log.error("Failed to auto-approve bulk loan request {}: {}", bulkLoanRequest.getRequestId(), e.getMessage(), e);
                }
            }

            // Update summary status
            final int finalApprovedCount = approvedCount;
            final int finalFailedCount = failedCount;
            bulkLoanSummaryRepository.findByBatchId(batchId).ifPresent(summary -> {
                summary.setStatus(BulkUploadStatus.APPROVED.name());
                summary.setReviewedBy(reviewerName);
                summary.setReviewedById(reviewerId);
                summary.setReviewedDate(Timestamp.valueOf(LocalDateTime.now()));
                summary.setSuccessfulCount(finalApprovedCount);
                summary.setFailedCount(finalFailedCount);
                summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
                bulkLoanSummaryRepository.save(summary);
            });

            log.info("Auto-approve completed for batchId {}: {} approved, {} failed", batchId, approvedCount, failedCount);
        } catch (Exception e) {
            log.error("Error during auto-approve for batchId {}: {}", batchId, e.getMessage(), e);
        } finally {
            TokenContextHolder.clear();
        }
    }

    public void processBulkLoanApproval(BulkLoanRequestModel bulkLoanRequest, UserProfileDto userProfile, String comment, LocalDate businessDate) {
        try {
            log.info("Processing bulk loan approval for Bulk Loan Request ID: {}, Comment: {}", bulkLoanRequest.getRequestId(), comment);

            if (LoanRepaymentPattern.BULLET.name().equals(bulkLoanRequest.getRepaymentPattern())
                    && bulkLoanRequest.getBulletType() == null) {
                bulkLoanRequest.setBulletType(BulletType.NO_REPAYMENT);
            }

            String loanAccountNumber = commonUtil.generateUniqueLoanAccountNumber(bulkLoanRequest, loanRepository);
            log.info("Generated loan account number: {} for Bulk Loan Request ID: {}", loanAccountNumber, bulkLoanRequest.getRequestId());

            LoanModel loanModel = loanUploadMapper.mapBulkLoanRequestToLoanModel(bulkLoanRequest, loanAccountNumber, comment, businessDate);
            if (loanModel.getLoanId() == null) {
                loanModel.setLoanId(UUID.randomUUID());
            }
            log.info("Preparing loan record for Bulk Loan Request ID: {}", bulkLoanRequest.getRequestId());

            openInternalAccountForBulkLoan(loanModel, userProfile);
            disburseBulkLoan(loanModel, businessDate);
            List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = generateRepaymentSchedule(userProfile, loanModel);
            LocalDate dueDate = loanDisbursementService.getLongestDueDateForLoanId(loanRepaymentScheduleModels, loanModel.getLoanId());
            loanModel.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));
            loanModel.setStatus(LoanStatus.DISBURSED);
            loanModel.setApplicationStage(LoanActivityState.APPROVED);
            loanModel.setLoanBookingType("BULK_LOAN_BOOKING");
            loanModel.setLoanRequestType(LoanRequestType.BOOKING);
            LoanModel createdLoan = loanRepository.save(loanModel);
            log.info("Successfully saved loan record with Loan ID: {} for Bulk Loan Request ID: {}",
                    createdLoan.getLoanId(), bulkLoanRequest.getRequestId());
            bulkLoanRequest.setLoanId(createdLoan.getLoanId());
            bulkLoanRequest.setApplicationStage(LoanActivityState.APPROVED);
            updateRepaymentSchedulesWithLoanId(loanRepaymentScheduleModels, createdLoan.getLoanId());
            bulkLoanRequest.setLoanAccount(createdLoan.getLoanAccount());
            bulkLoanRequest.setLoanMaturityDate(createdLoan.getLoanMaturityDate());
            bulkLoanRequest.setBulletType(createdLoan.getBulletType());
            bulkLoanRequest.setStatus(LoanStatus.APPROVED);
            bulkLoanRequest.setFailureReason(null);
            bulkLoanRequestRepository.save(bulkLoanRequest);

            log.info("Successfully processed bulk loan approval and disbursement for Bulk Loan Request ID: {}, Loan ID: {}",
                    bulkLoanRequest.getRequestId(), createdLoan.getLoanId());

            // Send approval notifications
            sendBulkLoanApprovalNotification(loanModel, bulkLoanRequest);

            AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
            auditMetaInfoDto.setCustomerName(bulkLoanRequest.getCustomerName());
            auditMetaInfoDto.setAccountNumber(bulkLoanRequest.getAcctNo());
            auditMetaInfoDto.setLoanAmount(bulkLoanRequest.getPrincipal().toString());
            auditMetaInfoDto.setLoanProductName(bulkLoanRequest.getProductName());


        } catch (Exception e) {
            log.error("Error processing bulk loan approval for Bulk Loan Request ID: {}: {}",
                    bulkLoanRequest.getRequestId(), e.getMessage(), e);
            // Update bulk loan request with error status
            bulkLoanRequest.setStatus(LoanStatus.FAILED);
            String approvalFailureReason = "Failed to process loan approval: " + e.getMessage();
            if (bulkLoanRequest.getFailureReason() != null && !bulkLoanRequest.getFailureReason().trim().isEmpty()) {
                bulkLoanRequest.setFailureReason(bulkLoanRequest.getFailureReason() + "; " + approvalFailureReason);
            } else {
                bulkLoanRequest.setFailureReason(approvalFailureReason);
            }
            bulkLoanRequestRepository.save(bulkLoanRequest);
            throw new RuntimeException("Failed to process loan approval: " + e.getMessage(), e);
        }
    }

    private String formatUserFullName(UserProfileDto userProfile) {
        if (userProfile == null) {
            return null;
        }

        String firstName = userProfile.getFirstname() != null ? userProfile.getFirstname().trim() : "";
        String lastName = userProfile.getLastname() != null ? userProfile.getLastname().trim() : "";
        String fullName = (firstName + " " + lastName).trim();

        return fullName.isEmpty() ? null : fullName;
    }

    /**
     * Opens internal account for bulk loan using LoanModel directly
     */
    /**
     * Opens internal account for bulk loan using the standard account opening request builder.
     * Uses system token from thread-local context.
     */
    private void openInternalAccountForBulkLoan(LoanModel loanModel, UserProfileDto userProfile) {
        try {
            // Get system token from context (set at the start of async processing)
            String accessToken = TokenContextHolder.getSystemToken();
            if (accessToken == null) {
                throw new RuntimeException("System token not available in context. Ensure token is set before processing.");
            }

            // Use CommonUtil to formulate complete account opening request with all required fields
            AccountOpeningRequestDto accountOpeningRequestDto = commonUtil.formulateAccountOpeningRequest(
                    loanModel, propConfigs);

            log.info("BulkLoanProcessorAsync | openInternalAccountForBulkLoan | Opening internal account for Loan Account: {} with branch code: {}",
                    loanModel.getLoanAccount(), accountOpeningRequestDto.getBranchCode());

            AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(
                    accountOpeningRequestDto, accessToken).getBody();

            log.info("BulkLoanProcessorAsync | openInternalAccountForBulkLoan | Successfully opened internal account for Loan Account: {}",
                    loanModel.getLoanAccount());

            if (accountOpeningResponse == null) {
                throw new RuntimeException("Received null response from account opening service");
            }

        } catch (Exception e) {
            log.error("BulkLoanProcessorAsync | openInternalAccountForBulkLoan | Error opening internal account for Loan Account: {}: {}",
                    loanModel.getLoanAccount(), e.getMessage(), e);
            throw new RuntimeException("Failed to open internal account: " + e.getMessage(), e);
        }
    }

    /**
     * Disburses bulk loan directly without LoanRequestModel
     */
    /**
     * Disburses a bulk loan by delegating to the existing disbursement service.
     * Creates a temporary LoanRequestModel to leverage existing disbursement logic
     * which handles charges, taxes, tranches, and journal entries.
     *
     * @param loanModel The loan model to disburse
     */
    private void disburseBulkLoan(LoanModel loanModel, LocalDate businessDate) {
        try {
            log.info("BulkLoanProcessorAsync | disburseBulkLoan | Starting disbursement for Loan Account: {} with principal: {}",
                    loanModel.getLoanAccount(), loanModel.getPrincipal());
            LoanRequestModel tempLoanRequest = new LoanRequestModel();
            BeanUtils.copyProperties(loanModel, tempLoanRequest);
            tempLoanRequest.setLoanId(loanModel.getLoanId());
            tempLoanRequest.setLoanAccount(loanModel.getLoanAccount());
            tempLoanRequest.setStatus(LoanStatus.APPROVED);
            tempLoanRequest.setApplicationStage(LoanActivityState.APPROVED);
            tempLoanRequest.setIsLoanRequest(true);
            tempLoanRequest.setIsLoanRecord(false);
            tempLoanRequest.setApplyDefaultProductFees(true);
            Collection<LoanTranchModel> tranches = new ArrayList<>();

            log.info("BulkLoanProcessorAsync | disburseBulkLoan | Delegating to existing disbursement service with {} tranch(es). " +
                    "Charges will be automatically derived from product configuration.", tranches.size());


            TransactionJournalDto transactionJournalDto = buildJournalDtoRequest(loanModel, businessDate.toString());
            List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
            List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();


            TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                    .creditAmount(roundBigDecimalAmount(loanModel.getPrincipal()))
                    .creditAccountNumber(loanModel.getDisburseAcct())
                    .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s ", loanModel.getDisburseMethod(), loanModel.getProductName(), loanModel.getLoanAccount()))
                    .build();

            TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                    .debitAmount(roundBigDecimalAmount(loanModel.getPrincipal()))
                    .debitAccountNumber(loanModel.getLoanAccount())
                    .debitNarration(String.format("%s - Loan: %s - Loan Ref: %s ", loanModel.getDisburseMethod(), loanModel.getProductName(), loanModel.getLoanAccount()))
                    .build();

            creditEntries.add(creditEntry);
            debitEntries.add(debitEntry);

            transactionJournalDto.setCreditEntries(creditEntries);
            transactionJournalDto.setDebitEntries(debitEntries);


            JournalResponseStatus journalResponseStatus =  loanDisbursementService.disburseLoanToCustomer(loanModel, transactionJournalDto);
            if(!journalResponseStatus.is_posting_success()) {
                log.error("Error processing bulk loan booking posting with id {}  response {} " ,loanModel.getRequestId(),  journalResponseStatus);
                throw new BadRequestException(journalResponseStatus.getError_message());
            }
            loanModel.setDisburseDate(Timestamp.valueOf(businessDate.atStartOfDay()));

            log.info("BulkLoanProcessorAsync | disburseBulkLoan | Bulk loan disbursement completed successfully for Loan Account: {}",
                    loanModel.getLoanAccount());

        } catch (Exception e) {
            log.error("BulkLoanProcessorAsync | disburseBulkLoan | Error disbursing loan for Loan Account: {}: {}",
                    loanModel.getLoanAccount(), e.getMessage(), e);
            throw new RuntimeException("Failed to disburse loan: " + e.getMessage(), e);
        }
    }

    private TransactionJournalDto buildJournalDtoRequest(LoanModel loanModel, String txnValueDate) {


        return TransactionJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loanModel.getCreatedBy())
                .approvedBy(loanModel.getReviewedBy())
                .transactionCategory(TRANSACTION_CATEGORY)
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(loanModel.getTransactionSubSource())
                .initiatedByBranchCode(loanModel.getInitiatorBranch())
                .approvedByBranchCode(loanModel.getReviewerBranch())
                .thirdPartySource(SYSTEM_NAME)
                .initiatedDate(getUTCDateTimeStamp())
                .currencyCode(loanModel.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .valueDate(txnValueDate)
                .loanContractId(loanModel.getLoanAccount())
                .isFuture(false)
                .isCrossCurrency(false)
                .daoCode(loanModel.getRelationshipOfficerCode())
                .build();
    }

    /**
     * Creates a default tranch for bulk loan disbursement.
     * Bulk loans have a single tranch for the full principal amount.
     *
     * @param bulkLoanRequest The bulk loan request
     * @param loanId          The loan ID
     * @return Collection containing a single default tranch
     */
    private Collection<LoanTranchModel> createDefaultTranchForBulkLoan(LoanModel bulkLoanRequest, UUID loanId) {
        LoanTranchModel defaultTranch = new LoanTranchModel();
        defaultTranch.setLoanId(loanId);
        defaultTranch.setTranchId(1);
        defaultTranch.setAmount(bulkLoanRequest.getPrincipal());
        defaultTranch.setApplicableTranchMethod(bulkLoanRequest.getApplicableTranchMethod());
        defaultTranch.setDisburseMethod(bulkLoanRequest.getDisburseMethod());
        defaultTranch.setTranchStatus(LoanStatus.APPROVED);
        defaultTranch.setDisbursementStatus(DisbursementStatusEnum.PENDING);
        defaultTranch.setScheduledDisbursementDate(LocalDateTime.now());
        defaultTranch.setCreatedBy(bulkLoanRequest.getCreatedBy());
        defaultTranch.setCreatedById(bulkLoanRequest.getCreatedById());
        defaultTranch.setDateCreated(LocalDateTime.now());
        defaultTranch.setRequestId(bulkLoanRequest.getRequestId());
        List<LoanTranchModel> tranches = new ArrayList<>();
        tranches.add(defaultTranch);

        log.info("BulkLoanProcessorAsync | createDefaultTranchForBulkLoan | Created default tranch with amount: {} for loan: {}",
                bulkLoanRequest.getPrincipal(), loanId);

        return tranches;
    }


    private List<ChargeRequestDto> buildDisbursementCharges(ProductResponseDto product) {
        try {
            List<ChargeRequestDto> charges = chargeUtilityService.buildDisbursementCharges(product);
            log.info("Successfully built {} disbursement charges for product {}",
                    charges != null ? charges.size() : 0,
                    product != null && product.getResponseData() != null ? product.getResponseData().getId() : "unknown");
            return charges != null ? charges : new ArrayList<>();
        } catch (Exception e) {
            log.error("Error building disbursement charges for product {}: {}",
                    product != null && product.getResponseData() != null ? product.getResponseData().getId() : "unknown",
                    e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Updates repayment schedules with the actual loan ID after loan is saved.
     *
     * @param schedules    List of repayment schedule models
     * @param actualLoanId The actual loan ID from the saved loan
     */
    private void updateRepaymentSchedulesWithLoanId(List<LoanRepaymentScheduleModel> schedules, UUID actualLoanId) {
        if (schedules != null && !schedules.isEmpty()) {
            schedules.forEach(schedule -> schedule.setLoanId(actualLoanId));
            loanRepaymentScheduleRepository.saveAll(schedules);
            log.info("Updated {} repayment schedules with actual Loan ID: {}", schedules.size(), actualLoanId);
        }
    }

    private List<LoanRepaymentScheduleModel> generateRepaymentSchedule(UserProfileDto userProfile, LoanModel loanDetails) {
        List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = new ArrayList<>();
        try {

            LocalDate endDate = loanUploadRepaymentScheduleService.calculateLoanEndDate(LocalDate.now(), loanDetails.getTenorValue(), loanDetails.getTenorPeriod().name());
            List<LoanRepaymentScheduleDto> loanRepaymentScheduleDtos =
                    loanUploadRepaymentScheduleService.generateLoanRepaymentScheduleUpload(userProfile, loanDetails, endDate, BigDecimal.ZERO, 0);
            log.info("Successfully generated repayment schedule for Loan ID: {}", loanDetails.getLoanId());
            for (LoanRepaymentScheduleDto dto : loanRepaymentScheduleDtos) {
                LoanRepaymentScheduleModel model = new LoanRepaymentScheduleModel();
                setSchedule(model, dto);
                loanRepaymentScheduleModels.add(model);
            }

            loanRepaymentScheduleModels = loanRepaymentScheduleRepository.saveAll(loanRepaymentScheduleModels);

        } catch (Exception e) {
            log.error("Error generating repayment schedule for Loan ID: {}: {}", loanDetails.getLoanId(), e.getMessage(), e);
        }
        return loanRepaymentScheduleModels;
    }


    private void setSchedule(LoanRepaymentScheduleModel model, LoanRepaymentScheduleDto dto) {
        model.setGracePeriod(dto.getGracePeriod());
        model.setDueDate(dto.getDueDate());
        model.setScheduleStartDate(dto.getScheduleStartDate());
        model.setTotalAmount(dto.getTotalAmount());
        model.setPrincipal(dto.getPrincipal());
        model.setInterest(dto.getInterest());
        model.setPaymentStatus(dto.getPaymentStatus());
        model.setLoanStatus(dto.getLoanStatus());
        model.setCreatedBy(dto.getCreatedBy());
        model.setCreatedById(dto.getCreatedById());
        model.setDateCreated(dto.getDateCreated());
        model.setLastModifiedBy(dto.getLastModifiedBy());
        model.setLastModifiedById(dto.getLastModifiedById());
        model.setLastModifiedDate(dto.getLastModifiedDate());
        model.setLoanId(dto.getLoanId());
        model.setCurrency(dto.getCurrency());
        model.setTenantId(dto.getTenantId());
        model.setOpeningPrincipalBalance(dto.getOpeningPrincialBalance());
        model.setOutstandingPrincipalBalance(dto.getOutstandingPrincialBalance());
        model.setInterestAccrued(dto.getAccuredInterest());
        model.setDeferredInterest(dto.getDeferredInterest());
        model.setPeriodsInDay(dto.getPeriodsInDay());
    }

    private CustomerProfileResponseDto.CustomerProfileDto validateAndEnrichCustomerProfile(BulkLoanRequestModel bulkLoan, List<String> errors, String token) {
        CustomerProfileResponseDto.CustomerProfileDto customerProfileResponseDto = validateCustomerKYCProfile(bulkLoan.getCustomerId(), errors, token);
        if (customerProfileResponseDto != null) {
            List<ProfileDto> profiles = customerProfileResponseDto.getCustomer_profiles();
            if (profiles != null && !profiles.isEmpty()) {
                ProfileDto profile = profiles.get(0);

                String emailAddress = profile.getEmailAddress();
                if (emailAddress != null && !emailAddress.isEmpty()) {
                    bulkLoan.setEmails(emailAddress);
                }

                if (bulkLoan.getLoanTypeName().equalsIgnoreCase("INDIVIDUAL")) {
                    String firstName = profile.getFirstName();
                    String surName = profile.getSurname();
                    String fullName = Stream.of(firstName, surName)
                            .filter(s -> s != null && !s.isEmpty())
                            .collect(Collectors.joining(" "));
                    if (!fullName.isEmpty()) {
                        bulkLoan.setCustomerName(fullName);
                    }
                }
            }
        }
        return customerProfileResponseDto;
    }

    private CustomerProfileResponseDto.CustomerProfileDto validateCustomerKYCProfile(String customerId, List<String> errors, String token) {
        CustomerProfileResponseDto.CustomerProfileDto customerProfileDto = null;
        try {
            ResponseEntity<CustomerProfileResponseDto> response = customerManagementClient
                    .fetchCustomerProfile(customerId, "Bearer " + token);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                customerProfileDto = response.getBody().getCustomerProfile();
            }
        } catch (Exception ex) {
            errors.add("unable to retrieve customer details for customer id " + customerId + " " + ex.getMessage());
            log.error("unable to retrieve customer details" + ex.getMessage());
        }
        if (customerProfileDto != null) {
            if (!customerProfileDto.getStatus().equalsIgnoreCase(ACTIVE)
                    && !customerProfileDto.getApprovalStatus().equalsIgnoreCase(APPROVED)) {
                log.info("LoanUploadService | validateCustomerKYCProfile | Customer's KYC is Incomplete and Account Status is Inactive");
                errors.add("LoanUploadService's KYC is Incomplete and Account Status is Inactive");
            } else if (!customerProfileDto.getStatus().equalsIgnoreCase(ACTIVE)) {
                log.info("LoanUploadService | validateCustomerKYCProfile | Customer's Account Status is Inactive");
                errors.add("Customer's Account Status is Inactive");
            } else if (!customerProfileDto.getApprovalStatus().equalsIgnoreCase(APPROVED)) {
                log.info("LoanUploadService | validateCustomerKYCProfile | Customer's KYC is Incomplete");
                errors.add("Customer's KYC is Incomplete");
            }
        }
        return customerProfileDto;
    }


    /**
     * Builds disbursement charges for the given product
     *
     * @param product The product response containing charge information
     * @return List of ChargeRequestDto, or empty list if an error occurs
     */


    /**
     * Maps LoanUploadModel to LoanDto
     *
     * @param uploadModel The loan upload model to map
     * @param product     The product details (can be null)
     * @return LoanDto mapped from LoanUploadModel
     */
    private LoanDto mapToLoanDto(LoanUploadModel uploadModel, ProductResponseDto product) {
        LoanDto loanDto = new LoanDto();

        // Required fields
        loanDto.setCustomerId(uploadModel.getCustomerId() != null ? uploadModel.getCustomerId().toString() : null);
        loanDto.setAcctNo(uploadModel.getAcctNo());
        loanDto.setPrincipal(uploadModel.getPrincipal() != null ? BigDecimal.valueOf(uploadModel.getPrincipal()) : null);
        loanDto.setInterestRate(uploadModel.getInterestRate() != null ? BigDecimal.valueOf(uploadModel.getInterestRate()) : null);
        loanDto.setTenorValue(uploadModel.getTenorValue());

        // Enum conversions with null safety
        if (uploadModel.getTenorPeriod() != null) {
            try {
                loanDto.setTenorPeriod(LoanTenorPeriod.valueOf(uploadModel.getTenorPeriod()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid tenor period: {}. Defaulting to DAYS", uploadModel.getTenorPeriod());
                loanDto.setTenorPeriod(LoanTenorPeriod.DAYS);
            }
        }

        // Product fields
        if (product != null && product.getResponseData() != null) {
            loanDto.setProductId(product.getResponseData().getId());
            loanDto.setProductType(product.getResponseData().getProductTypeId());
        } else if (uploadModel.getProductId() != null) {
            loanDto.setProductId(uploadModel.getProductId());
        }

        // Optional fields
        loanDto.setLoanPurpose(uploadModel.getProductPurpose());
        loanDto.setDisburseAcct(uploadModel.getDisburseAcct());
        loanDto.setRepaymentAcct(uploadModel.getRepaymentAcct());
        loanDto.setRepaymentStartDate(uploadModel.getRepaymentStartDate());

        // Enum conversions for optional fields
        if (uploadModel.getRepaymentFrequency() != null) {
            try {
                loanDto.setRepaymentFrequency(LoanRepaymentFrequency.valueOf(uploadModel.getRepaymentFrequency()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid repayment frequency: {}", uploadModel.getRepaymentFrequency());
            }
        }

        if (uploadModel.getRepaymentPattern() != null) {
            try {
                loanDto.setRepaymentPattern(LoanRepaymentPattern.valueOf(uploadModel.getRepaymentPattern()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid repayment pattern: {}", uploadModel.getRepaymentPattern());
            }
        }

        if (uploadModel.getDisburseMethod() != null) {
            try {
                loanDto.setDisburseMethod(DisbursementMethodEnum.valueOf(uploadModel.getDisburseMethod()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid disbursement method: {}", uploadModel.getDisburseMethod());
            }
        }

        if (uploadModel.getDisbursementAccountSource() != null) {
            try {
                loanDto.setDisbursementAccountSource(DisbursementAccountSourceEnum.valueOf(uploadModel.getDisbursementAccountSource()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid disbursement account source: {}", uploadModel.getDisbursementAccountSource());
            }
        }

        if (uploadModel.getRepaymentSource() != null) {
            try {
                loanDto.setRepaymentSource(RepaymentAccountSourceEnum.valueOf(uploadModel.getRepaymentSource()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid repayment source: {}", uploadModel.getRepaymentSource());
            }
        }

        if (uploadModel.getInterestAccrualOption() != null) {
            try {
                loanDto.setInterestAccrualOption(InterestAccrualOptionEnum.valueOf(uploadModel.getInterestAccrualOption()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid interest accrual option: {}", uploadModel.getInterestAccrualOption());
            }
        }

        // Relationship officer fields
        if (uploadModel.getRelationshipOfficer() != null) {
            loanDto.setRelationshipOfficer(uploadModel.getRelationshipOfficer().toString());
        }
        loanDto.setRelationshipOfficerName(uploadModel.getRelationshipOfficerName());
        loanDto.setRelationshipOfficerEmail(uploadModel.getRelationshipOfficerEmail());

        // Moratorium fields
        loanDto.setIsMoratoriumReq(uploadModel.getIsMoratoriumReq());
        loanDto.setMoratoriumValue(uploadModel.getMoratoriumValue());
        loanDto.setMoratoriumPeriod(uploadModel.getMoratoriumPeriod());

        if (uploadModel.getMoratoriumDuration() != null) {
            try {
                loanDto.setMoratoriumDuration(MoratoriumDuration.valueOf(uploadModel.getMoratoriumDuration()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid moratorium duration: {}", uploadModel.getMoratoriumDuration());
            }
        }

        // Equity contribution
        if (uploadModel.getEquityContribution() != null) {
            loanDto.setEquityContribution(BigInteger.valueOf(uploadModel.getEquityContribution()));
        }

        // Default values
        loanDto.setLoanRequestType(LoanRequestType.BOOKING);
        loanDto.setInitiateDisbursement(true);
        loanDto.setIsDisburseNotificationReq(uploadModel.getIsDisburseNotReq() != null ? uploadModel.getIsDisburseNotReq() : false);

        return loanDto;
    }

    private void setPenaltyOnLoan(ProductResponseDto.ProductDataDto productDataDto, LoanDto loanDto) {
        if (productDataDto.isHasPenalty() && productDataDto.getChargeAndTaxResponse() != null) {
            loanDto.setPenalInterest(BigDecimal.valueOf(productDataDto.getChargeAndTaxResponse().getInterestRate()));
        } else {
            loanDto.setPenalInterest(BigDecimal.ZERO);
        }
    }

    private void setBulkLoanPenalty(ProductResponseDto.ProductDataDto productDataDto, BulkLoanRequestModel bulkLoanRequest) {
        if (productDataDto.isHasPenalty() && productDataDto.getChargeAndTaxResponse() != null) {
            bulkLoanRequest.setPenalInterest(BigDecimal.valueOf(productDataDto.getChargeAndTaxResponse().getInterestRate()));
        } else {
            bulkLoanRequest.setPenalInterest(BigDecimal.ZERO);
        }
    }

    public void validateObligorLimitNew(LoanDto loanDto, String token, boolean isALoanBookingRequest) {

        try {
            if (loanDto.getCustomerId() != null && !loanDto.getCustomerId().isEmpty()) {
                String customerCategory = "Individual";
                BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(loanDto.getCustomerId(), token, customerCategory);

                if (obligorLimit == null) {
                    log.warn("No obligor limit found for customer: {} - using individual and global limit", loanDto.getCustomerId());
                    return;
                }
                commonUtil.customerWithinAllowedObligorLimit(loanDto, obligorLimit, isALoanBookingRequest);
            }
        } catch (ObligorLimitException e) {
            log.error("Failed to validate obligor limit for customer: {}", loanDto.getCustomerId(), e);
            throw new InsufficientFundsException("Unable to validate obligor limit. Please try again later.");
        }
    }


    private boolean isLoanTenorWithinProductMinAndMax(LoanDto loan, ProductResponseDto product) {

        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());

        return CommonUtil.isLoanTenorWithinRange(
                BigDecimal.valueOf(loan.getTenorValue()),
                loan.getTenorPeriod(),
                BigDecimal.valueOf(product.getResponseData().getMinLoanTenure()),
                product.getResponseData().getMinLoanTenurePeriod(),
                BigDecimal.valueOf(product.getResponseData().getMaxLoanTenure()),
                product.getResponseData().getMaxLoanTenurePeriod(),
                isActual360);
    }

    public static BigDecimal convertToWeeks(BigDecimal value, LoanTenorPeriod duration, boolean isActual360) {
        BigDecimal totalDays;

        switch (duration) {
            case HOURS:
                totalDays = value.divide(BigDecimal.valueOf(HOURS_IN_DAY), 2, RoundingMode.HALF_UP);
                break;
            case DAYS:
                totalDays = value;
                break;
            case WEEKS:
                return value;
            case MONTHS:
                totalDays = value.multiply(isActual360 ? BigDecimal.valueOf(DAYS_IN_MONTH) : getActualMonthAverageDays());
                break;
            case YEARS:
                totalDays = value.multiply(isActual360 ? BigDecimal.valueOf(360) : BigDecimal.valueOf(DAYS_IN_YEAR));
                break;
            default:
                throw new BadRequestException("Invalid duration: " + duration);
        }

        return totalDays.divide(BigDecimal.valueOf(DAYS_IN_WEEK), 2, RoundingMode.HALF_UP);
    }

    private boolean isPrincipalAmountWithinProductMinAndMax(LoanDto updatedLoan, ProductResponseDto.ProductDataDto productModel) {
        return isBetween(updatedLoan.getPrincipal(), productModel.getMinLoanPrincipal(), productModel.getMaxLoanPrincipal());
    }

    private void validatePrincipalAmount(LoanDto loanDto, ProductResponseDto product, List<String> errors) {
        if (loanDto == null || product == null || product.getResponseData() == null) {
            return;
        }

        BigDecimal principal = loanDto.getPrincipal();
        BigDecimal minLoanPrincipal = product.getResponseData().getMinLoanPrincipal();
        BigDecimal maxLoanPrincipal = product.getResponseData().getMaxLoanPrincipal();

        if (principal == null) {
            errors.add("Principal amount is required");
            return;
        }

        if (minLoanPrincipal == null || maxLoanPrincipal == null) {
            return;
        }

        if (!isPrincipalAmountWithinProductMinAndMax(loanDto, product.getResponseData())) {
            errors.add(String.format("Principal amount %.2f is outside the allowed range [%.2f, %.2f]",
                    principal, minLoanPrincipal, maxLoanPrincipal));
        }
    }

    private String resolveCustomerCategory(BulkLoanRequestModel bulkLoan,
                                           CustomerProfileResponseDto.CustomerProfileDto customerProfileResponseDto) {
        if (customerProfileResponseDto != null && customerProfileResponseDto.getCustomerType() != null
                && !customerProfileResponseDto.getCustomerType().trim().isEmpty()) {
            return customerProfileResponseDto.getCustomerType().trim();
        } else {
            return "";
        }
    }

    private void validateAccountsBelongToSameCustomer(BulkLoanRequestModel bulkLoan,
                                                      AccountRetrieverResponseDto.AccountValue mainAccountValue,
                                                      List<String> errors) {
        if (bulkLoan == null || mainAccountValue == null) {
            return;
        }

        String mainAccountCustomerId = mainAccountValue.getCustomerId() == null
                ? null
                : mainAccountValue.getCustomerId().trim();

        if (mainAccountCustomerId == null || mainAccountCustomerId.isEmpty()) {
            errors.add("Customer ID not found for account number " + bulkLoan.getAcctNo());
            return;
        }

        validateLinkedAccountCustomer(bulkLoan.getAcctNo(), bulkLoan.getDisburseAcct(), mainAccountCustomerId,
                "Disbursement account", errors);
        validateLinkedAccountCustomer(bulkLoan.getAcctNo(), bulkLoan.getRepaymentAcct(), mainAccountCustomerId,
                "Repayment account", errors);
    }

    private void validateLinkedAccountCustomer(String mainAccountNumber,
                                               String linkedAccountNumber,
                                               String expectedCustomerId,
                                               String accountLabel,
                                               List<String> errors) {
        if (linkedAccountNumber == null || linkedAccountNumber.trim().isEmpty()) {
            return;
        }

        String trimmedLinkedAccountNumber = linkedAccountNumber.trim();
        if (mainAccountNumber != null && trimmedLinkedAccountNumber.equals(mainAccountNumber.trim())) {
            return;
        }

        try {
            AccountRetrieverResponseDto linkedAccountDetails = commonUtil.fetchAccountDetails(trimmedLinkedAccountNumber);
            if (linkedAccountDetails == null || linkedAccountDetails.getValue() == null
                    || linkedAccountDetails.getValue().getCustomerId() == null
                    || linkedAccountDetails.getValue().getCustomerId().trim().isEmpty()) {
                errors.add(accountLabel + " customer details not found for account " + trimmedLinkedAccountNumber);
                return;
            }

            String linkedAccountCustomerId = linkedAccountDetails.getValue().getCustomerId().trim();
        } catch (Exception ex) {
            log.error("Failed to validate {} ownership for account {}: {}", accountLabel, trimmedLinkedAccountNumber,
                    ex.getMessage(), ex);
            errors.add("Unable to validate " + accountLabel.toLowerCase() + " ownership for account " + trimmedLinkedAccountNumber);
        }
    }

    private boolean isBetween(BigDecimal value, BigDecimal minValue, BigDecimal maxValue) {
        return value.compareTo(minValue) >= 0 && value.compareTo(maxValue) <= 0;
    }

    /**
     * Validates and fetches product details for the given product code
     *
     * @param productCode The product code to validate and fetch
     * @param errors      List to collect validation errors
     * @return ProductResponseDto if found, null otherwise
     */
    private ProductResponseDto validateRequestAndFetchProductDetails(AccountRetrieverResponseDto.AccountValue accountValue, String productCode, List<String> errors) {
        ProductResponseDto product = null;
        try {
            String accessToken = TokenContextHolder.getSystemToken();
            if (accessToken == null) {
                errors.add("Authentication error: system token not available");
                return null;
            }
            product = retrieveProductDetails.retrieveProductDetailsByCode(productCode, "Bearer " + accessToken);
            if (product == null || product.getResponseData() == null) {
                errors.add("Product details not found for product code " + productCode);
                return null;
            }

            ProductResponseDto.ProductDataDto productDataDto = product.getResponseData();
            String productTypeName = productDataDto.getProductTypeName();

            if (productTypeName == null
                    || (!"Corporate".equalsIgnoreCase(productTypeName.trim())
                    && !"Individual".equalsIgnoreCase(productTypeName.trim()))
            ) {
                errors.add("Incorrect product code  " + productCode);
            }

            if (!productDataDto.isActive()) {
                errors.add("Product is inactive");
            }

            if (productDataDto.getCurrency() == null) {
                errors.add("Currency on Product " + productCode + " is empty");
            }

            if (productDataDto.getCurrency() != null &&  accountValue.getCurrencyCode() != null &&
                    !productDataDto.getCurrency().equalsIgnoreCase(accountValue.getCurrencyCode())) {
                errors.add("Product currency mismatch");
            }

        } catch (Exception ex) {
            errors.add("Unable to retrieve product details for product code " + productCode);
            log.error("Unable to retrieve product details for product code {}: {}", productCode, ex.getMessage(), ex);
        }
        return product;
    }

    /**
     * Validates that the interest rate is within the allowed range for the product
     *
     * @param interest  The interest rate to validate
     * @param product   The product response containing min/max interest rate constraints
     * @param productId The product ID for error messages
     * @param errors    List to collect validation errors
     */
    private void validateInterestRate(BigDecimal interest, ProductResponseDto product, UUID productId, List<String> errors) {
        if (product == null || product.getResponseData() == null) {
            return;
        }

        if (interest == null) {
            errors.add("Interest rate is required");
            return;
        }

        BigDecimal minInterestRate = product.getResponseData().getMinInterestRate();
        BigDecimal maxInterestRate = product.getResponseData().getMaxInterestRate();

        if (minInterestRate != null && maxInterestRate != null) {
            if (interest.compareTo(minInterestRate) < 0 || interest.compareTo(maxInterestRate) > 0) {
                errors.add(String.format("Interest rate %.2f%% is outside the allowed range [%.2f%%, %.2f%%]",
                        interest, minInterestRate, maxInterestRate));
            }
        } else if (minInterestRate != null && interest.compareTo(minInterestRate) < 0) {
            errors.add(String.format("Interest rate %.2f%% is below the minimum allowed rate %.2f%%",
                    interest, minInterestRate));
        } else if (maxInterestRate != null && interest.compareTo(maxInterestRate) > 0) {
            errors.add(String.format("Interest rate %.2f%% exceeds the maximum allowed rate %.2f%%",
                    interest, maxInterestRate));
        }
    }

    /**
     * Updates the bulk upload summary status for a given batch ID.
     *
     * @param batchId The batch ID to update
     * @param status  The new status to set (e.g., "VALIDATED", "FAILED")
     */
    private void updateBulkUploadSummaryStatus(String batchId, String status) {
        if (batchId == null) {
            return;
        }

        bulkLoanSummaryRepository.findByBatchId(batchId).ifPresent(summary -> {
            summary.setStatus(status);
            summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
            bulkLoanSummaryRepository.save(summary);
            log.info("Updated bulk upload summary status to {} for batch ID: {}", status, batchId);
        });
    }

    private void updateBulkLoanSummaryWithCounts(String batchId) {
        if (batchId == null) {
            return;
        }

        bulkLoanSummaryRepository.findByBatchId(batchId).ifPresent(summary -> {
            int successfulCount = (int) bulkLoanRequestRepository.countByBatchIdAndStatus(batchId, LoanStatus.SUCCESSFUL);
            int failedCount = (int) bulkLoanRequestRepository.countByBatchIdAndStatus(batchId, LoanStatus.FAILED);

            summary.setSuccessfulCount(successfulCount);
            summary.setFailedCount(failedCount);
            summary.setStatus(successfulCount == 0 ? BulkUploadStatus.FAILED.name() : BulkUploadStatus.VALIDATED.name());
            summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
            bulkLoanSummaryRepository.save(summary);
            log.info("Updated bulk loan summary for batchId {}: successfulCount={}, failedCount={}", batchId, successfulCount, failedCount);
        });
    }

    /**
     * Sends in-app and email notifications for bulk loan approval.
     * Generates notification events and sends emails to loan initiator and approvers.
     *
     * @param loanModel       The approved loan model
     * @param bulkLoanRequest The bulk loan request model
     */
    private void sendBulkLoanApprovalNotification(LoanModel loanModel, BulkLoanRequestModel bulkLoanRequest) {
        try {
            log.info("Sending bulk loan approval notifications for Loan ID: {}, Bulk Loan Request ID: {}",
                    loanModel.getLoanId(), bulkLoanRequest.getRequestId());

            // Generate & persist in-app notification event
            inAppNotificationService.generateInAppNotificationEvent(
                    NotificationEventType.LOAN_APPROVAL_EVENT,
                    true,
                    loanModel.getLoanId());

            // Send email notification for successful loan approval
            if (LoanActivityState.APPROVED.equals(loanModel.getApplicationStage())) {
                emailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction(loanModel);
                log.info("Email notification sent for approved bulk loan ID: {}", loanModel.getLoanId());
            }
        } catch (Exception e) {
            log.error("Error sending bulk loan approval notification for Loan ID: {}: {}",
                    loanModel.getLoanId(), e.getMessage(), e);
            // Don't fail the approval process if notification fails
        }
    }

}
