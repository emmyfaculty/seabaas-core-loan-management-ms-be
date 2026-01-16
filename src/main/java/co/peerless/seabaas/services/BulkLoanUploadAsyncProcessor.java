package co.peerless.seabaas.services;

import co.peerless.seabaas.client.account.opening.AccountOpeningClient;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningResponseDto;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.customer.enquiries.CustomerEnquiriesProfileResponseDto;
import co.peerless.seabaas.client.customer.enquiries.CustomerEnquiriesProfileRetrieverService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.ChargeRequestDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.DayCountConvention;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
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
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.InsufficientFundsException;
import co.peerless.seabaas.exceptions.ObligorLimitException;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static co.peerless.seabaas.services.LoanService.ACTIVE;
import static co.peerless.seabaas.services.LoanService.APPROVED;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_MONTH;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_WEEK;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_YEAR;
import static co.peerless.seabaas.util.CommonUtil.HOURS_IN_DAY;
import static co.peerless.seabaas.util.CommonUtil.getActualMonthAverageDays;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;

@Service
public class BulkLoanUploadAsyncProcessor {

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
    private final LoanRequestRepository loanRequestRepository;
    private final CustomerEnquiriesProfileRetrieverService customerEnquiriesProfileRetrieverService;
    private final LoanRepository loanRepository;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanUploadRepaymentScheduleService loanUploadRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final AccountOpeningClient accountOpeningClient;
    private final PropConfigs propConfigs;


    public BulkLoanUploadAsyncProcessor(RetrieveUserDetailsService retrieveUserDetailsService,
                                        SystemUserAuthenticationService systemUserAuthenticationService,
                                        CamsService camsService,
                                        RetrieveProductCreditFactoryDetails retrieveProductDetails,
                                        ChargeUtilityService chargeUtilityService,
                                        ObjectMapper objectMapper, CommonUtil commonUtil,
                                        ModelMapper modelMapper, ChargeService chargeService,
                                        LoanRequestRepository loanRequestRepository,
                                        CustomerEnquiriesProfileRetrieverService customerEnquiriesProfileRetrieverService,
                                        LoanRepository loanRepository, LoanDisbursementService loanDisbursementService,
                                        LoanUploadRepaymentScheduleService loanUploadRepaymentScheduleService,
                                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                        AccountOpeningClient accountOpeningClient,
                                        PropConfigs propConfigs) {
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.systemUserAuthenticationService = systemUserAuthenticationService;
        this.camsService = camsService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.chargeUtilityService = chargeUtilityService;
        this.objectMapper = objectMapper;
        this.commonUtil = commonUtil;
        this.modelMapper = modelMapper;
        this.chargeService = chargeService;
        this.loanRequestRepository = loanRequestRepository;
        this.customerEnquiriesProfileRetrieverService = customerEnquiriesProfileRetrieverService;
        this.loanRepository = loanRepository;
        this.loanDisbursementService = loanDisbursementService;
        this.loanUploadRepaymentScheduleService = loanUploadRepaymentScheduleService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.accountOpeningClient = accountOpeningClient;
        this.propConfigs = propConfigs;
    }

    @Async
    public void processBulkLoanUploadRequestsAsync(List<LoanUploadModel> loanRequests) {
        try {
            if (loanRequests == null || loanRequests.isEmpty()) {
                log.info("No loan requests provided for async processing");
                return;
            }

            log.info("Starting async processing of {} bulk loan upload requests", loanRequests.size());

            // Filter only PENDING records for processing - skip FAILED and already processed records
            List<LoanUploadModel> pendingRequests = loanRequests.stream()
                    .filter(loan -> loan != null && "PENDING".equals(loan.getValidationStatus()))
                    .collect(Collectors.toList());

            if (pendingRequests.isEmpty()) {
                log.info("No pending loan requests to process. All {} requests were either successful, failed, or already processed.", loanRequests.size());
                return;
            }

            log.info("Processing {} pending loan requests asynchronously (filtered from {} total requests)",
                    pendingRequests.size(), loanRequests.size());

            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            log.info("Retrieved system user access token for loan processing");

            DecodeDto decodeDto = new DecodeDto();
            decodeDto.setToken(accessToken);
            UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, accessToken);
            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }


            // Delegate to actual processing - only PENDING records
            processLoanUploadRequests(new ArrayList<>(pendingRequests), decodeDto, userProfile, businessData.getDate());

            log.info("Completed async processing of {} pending bulk loan upload requests", pendingRequests.size());
        } catch (Exception e) {
            log.error("Error processing bulk loan upload requests asynchronously: {}", e.getMessage(), e);
        }
    }

    private void processLoanUploadRequests(List<LoanUploadModel> loanRequests,
                                           DecodeDto decodeDto,
                                           UserProfileDto userProfile,
                                           String businessDate) {


        for (LoanUploadModel uploadModel : loanRequests) {
            try {
                List<String> errors = new ArrayList<>();
                log.info("Processing loan request: Customer ID = {}, Account No = {}", uploadModel.getCustomerId(), uploadModel.getAcctNo());

                // Get and validate product info
                ProductResponseDto product = validateRequestAndFetchProductDetails(uploadModel.getProductId(), errors);
                if (product == null) {
                    throw new BadRequestException("Product details not found for product id " + uploadModel.getProductId());
                }


                // map this uploadModel to loanDto
                LoanDto loanDto = mapToLoanDto(uploadModel, product);
                validateObligorLimitNew(loanDto, decodeDto.getToken(), true);
                boolean isValidationSuccess = commonUtil.validatePortfolio(product, loanDto, false);

                if (!isValidationSuccess) {
                    throw new BadRequestException("The booked loans exceed the portfolio limit. Please try with smaller principal amounts.");
                }

                if (!isPrincipalAmountWithinProductMinAndMax(loanDto, product.getResponseData())) {
                }

                //check if the loan tenor is within the product minimum and maximum loan tenor
                if (!isLoanTenorWithinProductMinAndMax(loanDto, product)) {
                }
                CustomerEnquiriesProfileResponseDto.CustomerProfileDto customerProfileResponseDto = validateCustomerKYCProfile(String.valueOf(uploadModel.getCustomerId()), errors);
                loanDto.setCustomerName(customerProfileResponseDto != null ? customerProfileResponseDto.getCustomerType() : null);
//                List<ChargeRequestDto> charges = buildDisbursementCharges(product);
                if (loanDto.getAcctNo() != null) {
                    AccountRetrieverResponseDto.AccountValue accountValue = commonUtil.getCustomerBranchCodeAndValidateAccountNumber(loanDto.getDisbursementAccountSource(), loanDto.getAcctNo(), loanDto.getCustomerId());
                    log.info("Customer branch code: {}", accountValue.getBranchCode());
                    loanDto.setCustomerBranch(accountValue.getBranchCode());
                    loanDto.setBvn(accountValue.getBvn());
                    loanDto.setCustomerName(accountValue.getAccountName());
                    loanDto.setAccountUUID(accountValue.getAccountUUID());
                }

                if (!errors.isEmpty()) {
                    log.error("Errors found for Customer ID {}: {}", uploadModel.getCustomerId(), String.join("; ", errors));
                    uploadModel.setFailureReason(String.join("; ", errors));
                    uploadModel.setValidationStatus("FAILED");
                    // TODO: Save the updated uploadModel with error status
                } else {
                    log.info("Product validation successful for Customer ID {}: Product ID = {}", uploadModel.getCustomerId(), uploadModel.getProductId());
                    // TODO: Continue with loan request processing
                    LoanRequestModel loanRequestModel = modelMapper.map(loanDto, LoanRequestModel.class);
                    setPenaltyOnLoan(product.getResponseData(), loanRequestModel);
                    loanRequestModel.setProductTypeName(product.getResponseData().getProductTypeName());
                    loanRequestModel.setProductCategoryName(product.getResponseData().getProductCategoryName());
                    loanRequestModel.setProductName(product.getResponseData().getName());
                    loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
                    loanRequestModel.setApplicationStage(LoanActivityState.INITIATED);
                    loanRequestModel.setDateCreated(getCurrentTimestamp());
                    loanRequestModel.setPreviousPrincipal(loanRequestModel.getPrincipal());
                    loanRequestModel.setIsSlab(false);
                    loanRequestModel.setIsInsiderLoan(false);
                    loanRequestModel.setInterestValueEffectiveDate(InterestValueEffectiveDateEnum.ON_APPROVAL);
                    loanRequestModel.setInterestRateType(InterestRateTypeEnum.FIXED);
                    loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
                    loanRequestModel.setLoanTypeName(uploadModel.getLoanType());
                    loanRequestModel.setIsLoanRecord(false);
                    loanRequestModel.setIsLoanRequest(false);
                    loanRequestModel.setIsLoanDraft(false);
                    
                    // Set grace period requirement based on product configuration
                    if (product.getResponseData().getChargeAndTaxResponse() != null
                            && product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue() > 0) {
                        loanRequestModel.setIsGraceReq(true);
                    } else {
                        loanRequestModel.setIsGraceReq(false);
                    }
                    
                    loanRequestModel.setSuperUser(true);
                    loanRequestModel.setStaff(false);
                    loanRequestModel.setCurrency(product.getResponseData().getCurrency());
                    loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
                    loanRequestModel.setTenantId(userProfile.getTenant_id());
                    loanRequestModel.setRepaymentChannel("Direct Debit");
                    loanRequestModel.setNotificationChannel("Email");
                    loanRequestModel.setCreatedById(userProfile.getId());
                    loanRequestModel.setAccountId(loanDto.getAccountUUID());
                    loanRequestModel.setBaseInterestRate(BigDecimal.ZERO);
                    loanRequestModel.setInterestRateSpread(BigDecimal.ZERO);
                    loanRequestModel.setInitiatorBranch(userProfile.getBranch());
                    loanRequestModel.setDisburseAmount(loanRequestModel.getPrincipal());
                    loanRequestModel.setCreatedBy(userProfile.getFirstname() + " " + userProfile.getLastname());

                    // Set grace period and value if charge and tax response exists
                    if (product.getResponseData().getChargeAndTaxResponse() != null) {
                        if (product.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure() != null) {
                            loanRequestModel.setGracePeriod(product.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure());
                            loanRequestModel.setGraceValue(product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue());
                        }
                    }

                    // Set customer category - use from customer profile if available, otherwise default to "Individual"
                    if (customerProfileResponseDto != null && customerProfileResponseDto.getCategoryOfCustomer() != null
                            && !customerProfileResponseDto.getCategoryOfCustomer().trim().isEmpty()) {
                        loanRequestModel.setCustomerCategory(customerProfileResponseDto.getCategoryOfCustomer());
                    } else if (loanRequestModel.getCustomerCategory() == null || loanRequestModel.getCustomerCategory().trim().isEmpty()) {
                        // Default to "Individual" if not set
                        loanRequestModel.setCustomerCategory("Individual");
                    }

                    loanRequestModel = loanRequestRepository.save(loanRequestModel);

//                    if (charges != null && !charges.isEmpty()) {
//                        CommonUtil.validateChargeTaxes(charges, product.getResponseData().getCode());
//                        chargeService.createChargesInBulkByLoanId(charges,
//                                loanRequestModel.getRequestId(), true,
//                                LoanRequestType.RESTRUCTURING.equals(loanDto.getLoanRequestType()) ? AccountEventEnum.Restructuring : AccountEventEnum.Disbursement);
//                    }
                    log.info("Successfully created loan request for Customer ID {}: Loan Request ID = {}", uploadModel.getCustomerId(), loanRequestModel.getRequestId());
                    processBulkLoanApproval(loanRequestModel, userProfile);


                }
            } catch (Exception exception) {

                log.error("Unexpected error processing loan request for Customer ID {}: {}", uploadModel.getCustomerId(), exception.getMessage(), exception);
                uploadModel.setFailureReason("Unexpected error: " + exception.getMessage());
                uploadModel.setValidationStatus("FAILED");
                // TODO: Save the updated uploadModel with error status
            }
        }

    }

    private void processBulkLoanApproval(LoanRequestModel loanRequestModel, UserProfileDto usecreatedLoan) {
        try {
            log.info("Processing loan approval for Loan Request ID: {}", loanRequestModel.getRequestId());
            loanRequestModel.setStatus(LoanStatus.APPROVED);
            loanRequestModel.setApplicationStage(LoanActivityState.APPROVED);
            loanRequestModel.setReviewedBy(loanRequestModel.getCreatedBy());
            loanRequestModel.setReviewedById(loanRequestModel.getCreatedById());
            loanRequestModel.setReviewedDate(getCurrentTimestamp());
            loanRequestModel.setReviewerBranch(loanRequestModel.getCustomerBranch() != null ? loanRequestModel.getCustomerBranch() : "HQ");
            loanRequestModel.setReviewerComment("Bulk loan upload - Auto approved");
            loanRequestModel.setLastModifiedBy(loanRequestModel.getCreatedBy());
            loanRequestModel.setLastModifiedById(loanRequestModel.getCreatedById());
            loanRequestModel.setLastModifiedDate(getCurrentTimestamp());

            String loanAccountNumber = CommonUtil.generateUniqueLoanAccountNumber(loanRequestModel, loanRequestRepository);
            loanRequestModel.setLoanAccount(loanAccountNumber);
            log.info("Generated loan account number: {} for Loan Request ID: {}", loanAccountNumber, loanRequestModel.getRequestId());


            LoanModel loanModel = new LoanModel();
            BeanUtils.copyProperties(loanRequestModel, loanModel);
            loanModel.setStatus(LoanStatus.DISBURSED);
            loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
            loanModel.setApplicationStage(LoanActivityState.PERFORMING);
            loanModel.setIsLoanRecord(true);
            loanModel.setIsGraceReq(false);


            LoanModel createdLoan = loanRepository.save(loanModel);
            List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels =
                    generateRepaymentSchedule(usecreatedLoan, createdLoan);

            LocalDate dueDate = loanDisbursementService.getLongestDueDateForLoanId(loanRepaymentScheduleModels, createdLoan.getLoanId());

            log.info("Created loan record with Loan ID: {} for Loan Request ID: {}", createdLoan.getLoanId(), loanRequestModel.getRequestId());

            // Update loan request with loan ID and set request status to INACTIVE
            loanRequestModel.setLoanId(createdLoan.getLoanId());
            loanRequestModel.setRequestStatus(RequestStatusEnum.INACTIVE);
            loanRequestModel.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));
            loanRequestRepository.save(loanRequestModel);


            createdLoan.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));
            loanRepository.save(createdLoan);

            // Open internal account for the loan
            openInternalAccount(loanRequestModel, usecreatedLoan);

            // Create and update tranches for disbursement
            Collection<LoanTranchModel> disbursements = commonUtil.approveAndUpdateTranches(loanRequestModel);
            if (disbursements != null && !disbursements.isEmpty()) {
                disbursements.forEach((disbursement) -> disbursement.setScheduledDisbursementDate(LocalDateTime.now()));
                loanRequestModel.setTranches(disbursements);
            }

            // Process loan disbursement
            Map<String, String> loanMap = new HashMap<>();
            AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
            auditMetaInfoDto.setCustomerName(loanRequestModel.getCustomerName());
            auditMetaInfoDto.setAccountNumber(loanRequestModel.getAcctNo());
            auditMetaInfoDto.setLoanAmount(loanRequestModel.getPrincipal().toString());
            auditMetaInfoDto.setLoanProductName(loanRequestModel.getProductName());

            loanDisbursementService.disburseLoanToCustomer(loanRequestModel, disbursements, loanMap, auditMetaInfoDto);

            createdLoan.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
            loanRepository.save(createdLoan);

            log.info("Successfully processed loan approval and disbursement for Loan Request ID: {}, Loan ID: {}",
                    loanRequestModel.getRequestId(), createdLoan.getLoanId());

        } catch (Exception e) {
            log.error("Error processing loan approval for Loan Request ID: {}: {}",
                    loanRequestModel.getRequestId(), e.getMessage(), e);
            // Update loan request with error status
            loanRequestModel.setStatus(LoanStatus.CLOSED_REJECTED);
            loanRequestModel.setApplicationStage(LoanActivityState.IN_ISSUE);
            loanRequestRepository.save(loanRequestModel);
            throw new RuntimeException("Failed to process loan approval: " + e.getMessage(), e);
        }
    }

    private void openInternalAccount(LoanRequestModel loanRequestModel, UserProfileDto userProfile) {
        try {
            String accessToken = systemUserAuthenticationService.getSystemUserToken();
            AccountOpeningRequestDto accountOpeningRequestDto = commonUtil.formulateAccountOpeningRequest(loanRequestModel, propConfigs);

            log.info("BulkLoanUploadAsyncProcessor | openInternalAccount | Opening internal account for Loan Request ID: {}",
                    loanRequestModel.getRequestId());

            AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(accountOpeningRequestDto, accessToken).getBody();

            log.info("BulkLoanUploadAsyncProcessor | openInternalAccount | Successfully opened internal account for Loan Request ID: {}, Response: {}",
                    loanRequestModel.getRequestId(), accountOpeningResponse != null ? "Success" : "Null response");
        } catch (Exception e) {
            log.error("BulkLoanUploadAsyncProcessor | openInternalAccount | Error opening internal account for Loan Request ID: {}: {}",
                    loanRequestModel.getRequestId(), e.getMessage(), e);
            throw new RuntimeException("Failed to open internal account: " + e.getMessage(), e);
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

    private CustomerEnquiriesProfileResponseDto.CustomerProfileDto validateCustomerKYCProfile(String customerId, List<String> errors) {
        CustomerEnquiriesProfileResponseDto.CustomerProfileDto customerProfileDto = null;
        try {
            customerProfileDto = customerEnquiriesProfileRetrieverService
                    .retrieveCustomerProfile(customerId);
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

    private void setPenaltyOnLoan(ProductResponseDto.ProductDataDto productDataDto, LoanRequestModel loanRequestModel) {
        if (productDataDto.isHasPenalty() && productDataDto.getChargeAndTaxResponse() != null) {
            loanRequestModel.setPenalInterest(BigDecimal.valueOf(productDataDto.getChargeAndTaxResponse().getInterestRate()));
        } else {
            loanRequestModel.setPenalInterest(BigDecimal.ZERO);
        }
    }

    public void validateObligorLimitNew(LoanDto loanDto, String token, boolean isALoanBookingRequest) {

        try {
            String customerCategory = "Individual";
            BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(loanDto.getCustomerId(), token, customerCategory);

            if (obligorLimit == null) {
                log.warn("No obligor limit found for customer: {} - using individual and global limit", loanDto.getCustomerId());
                return;
            }

            commonUtil.customerWithinAllowedObligorLimit(loanDto, obligorLimit, isALoanBookingRequest);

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

        return isBetween(
                convertToWeeks(BigDecimal.valueOf(loan.getTenorValue()), loan.getTenorPeriod(), isActual360),
                convertToWeeks(BigDecimal.valueOf(product.getResponseData().getMinLoanTenure()), product.getResponseData().getMinLoanTenurePeriod(), isActual360),
                convertToWeeks(BigDecimal.valueOf(product.getResponseData().getMaxLoanTenure()), product.getResponseData().getMaxLoanTenurePeriod(), isActual360));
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

    private boolean isBetween(BigDecimal value, BigDecimal minValue, BigDecimal maxValue) {
        return value.compareTo(minValue) >= 0 && value.compareTo(maxValue) <= 0;
    }

    /**
     * Validates and fetches product details for the given product ID
     *
     * @param productId The product ID to validate and fetch
     * @param errors    List to collect validation errors
     * @return ProductResponseDto if found, null otherwise
     */
    private ProductResponseDto validateRequestAndFetchProductDetails(UUID productId, List<String> errors) {
        ProductResponseDto product = null;
        try {
            product = retrieveProductDetails.retrieveProductDetails(productId);
        } catch (Exception ex) {
            errors.add("Unable to retrieve product details for product id " + productId);
            log.error("Unable to retrieve product details for product id {}: {}", productId, ex.getMessage(), ex);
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

        BigDecimal minInterestRate = product.getResponseData().getMinInterestRate();
        BigDecimal maxInterestRate = product.getResponseData().getMaxInterestRate();

        if (minInterestRate != null && maxInterestRate != null) {
            if (interest.compareTo(minInterestRate) < 0 || interest.compareTo(maxInterestRate) > 0) {
                errors.add(String.format("Interest rate %.2f%% is outside the allowed range [%.2f%%, %.2f%%] for product %s",
                        interest, minInterestRate, maxInterestRate, productId));
            }
        } else if (minInterestRate != null && interest.compareTo(minInterestRate) < 0) {
            errors.add(String.format("Interest rate %.2f%% is below the minimum allowed rate %.2f%% for product %s",
                    interest, minInterestRate, productId));
        } else if (maxInterestRate != null && interest.compareTo(maxInterestRate) > 0) {
            errors.add(String.format("Interest rate %.2f%% exceeds the maximum allowed rate %.2f%% for product %s",
                    interest, maxInterestRate, productId));
        }
    }
}
