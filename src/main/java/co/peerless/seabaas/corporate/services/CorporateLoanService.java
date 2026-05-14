package co.peerless.seabaas.corporate.services;

import co.peerless.seabaas.client.account.opening.AccountOpeningClient;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningResponseDto;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.customer.management.CustomerManagementClient;
import co.peerless.seabaas.client.customer.management.CustomerProfileRetrieverService;
import co.peerless.seabaas.client.investment.InvestmentCashLockClient;
import co.peerless.seabaas.client.investment.InvestmentLockResponseDto;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanDraftDto;
import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.LoanRepaymentDto;
import co.peerless.seabaas.dto.ObligorLimitResponseDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.ChargeRequestDto;
import co.peerless.seabaas.dto.request.CustomRepaymentDateRange;
import co.peerless.seabaas.dto.request.LoanCheckerRequestDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDraftDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperLoanRoutingDto;
import co.peerless.seabaas.dto.request.TranchCheckerRequestDto;
import co.peerless.seabaas.dto.request.TrancheRequest;
import co.peerless.seabaas.dto.response.DisbursementTrancheResponseDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.LoanSuggestionDto;
import co.peerless.seabaas.dto.response.ChargeResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.DayCountConvention;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanBookingChannel;
import co.peerless.seabaas.enums.LoanFetchType;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.TranchMethodEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import co.peerless.seabaas.model.lms.LoanActivityModel;
import co.peerless.seabaas.model.lms.LoanAssetModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanRestructuring;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.repository.lms.AdditionalFacilityDetailsRepo;
import co.peerless.seabaas.repository.lms.CustomerObligorLimitRepository;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanAssetRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanRestructuringRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.repository.lms.OverdraftContractRepository;
import co.peerless.seabaas.services.*;
import co.peerless.seabaas.util.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.acquireLock;
import static co.peerless.seabaas.util.CommonUtil.computeLoanInterestRate;
import static co.peerless.seabaas.util.CommonUtil.convertCustomTenorToDays;
import static co.peerless.seabaas.util.CommonUtil.convertToWeeks;
import static co.peerless.seabaas.util.CommonUtil.extractBranchCode;
import static co.peerless.seabaas.util.CommonUtil.generateUniqueLoanAccountNumber;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserProfile;
import static co.peerless.seabaas.util.CommonUtil.getTotalNumberOfDays;
import static co.peerless.seabaas.util.CommonUtil.releaseLock;
import static co.peerless.seabaas.util.CommonUtil.updateAdditionalDetails;
import static java.util.Collections.singleton;

/**
 * Service class responsible for handling corporate loan operations within the system.
 * <p>
 * This class contains business logic related to corporate loans, such as loan creation, processing,
 * and other loan-related tasks for corporate clients. It uses the Spring {@link Service} annotation to
 * indicate that it is a service bean and {@link RequiredArgsConstructor} to generate a constructor with
 * required dependencies.
 * </p>
 *
 * @version 1.0
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CorporateLoanService {

    public static final String MATURITY_DATE = "MaturityDate";
    public static HashMap<String, String> tokenMap = new HashMap<>();
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepository loanRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final OverdraftContractRepository overdraftContractRepository;
    private final CustomerObligorLimitRepository customerObligorLimitRepository;

    private final ModelMapper modelMapper;
    private final CorporateDisbursementMethodService disbursementMethodService;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanAssetRepository loanAssetRepository;
    private final AuditLogPublisherService auditLogPublisherService;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AccountOpeningClient accountOpeningClient;
    private final InAppNotificationService inAppNotificationService;
    private final EmailNotificationService emailNotificationService;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final CustomerManagementClient customerManagementClient;
    private final LoanTranchePersistenceService loanTranchePersistenceService;
    private final CommonUtil commonUtil;
    LocalDateTime startTime = LocalDateTime.now();
    ObjectMapper mapper = new ObjectMapper();
    private final PropConfigs propConfigs;
    private final String LOAN_TYPE_NAME = LoanTypesEnum.CORPORATE.toString();
    ProductResponseDto product = new ProductResponseDto();
    LoanActivityModel loanActivityModel = new LoanActivityModel();

    Map<String, String> loanMap = new HashMap<>();
    //    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanRepaymentScheduleServiceV1 loanRepaymentScheduleService;
    ObligorLimitResponseDto obligorLimitResponseDto = new ObligorLimitResponseDto();
    private static final String CUSTOMER_CATEGORY = "Corporate";
    private final InvestmentCashLockClient investmentCashLockClient;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    private final CustomerProfileRetrieverService customerProfileRetrieverService;
    private final LoanTranchRepository loanTranchRepository;
    private final ChargeService chargeService;
    private final RedisTemplate<String, String> redisTemplate;
    private final AccountRetrieverClient accountRetrieverClient;
    private final CamsService camsService;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final ChargeUtilityService chargeUtilityService;
    private final ObjectMapper objectMapper;

    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoanRequest(RequestBodyWrapperDto request) {
        mapper.registerModule(new JavaTimeModule());
        ProductResponseDto product;
        LoanResponseBodyDto loanResponse;
        Integer globalCreditLineLoanTenorDuration = 0;
        Integer loanContractTenorDuration = 0;

        try {
            UserProfileDto userProfile = getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
            tokenMap.put("ACCESS_TOKEN", token);
            UUID creditLineId = request.getLoan().getCreditLineId();

            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }
            LocalDate businessDate = LocalDate.parse(businessData.getDate());

            LoanTrancheValidationUtil.validateAndNormalizeLoanBookingTranches(request.getLoan(), businessDate);

            if (request.getLoan().getIsSlab() != null && request.getLoan().getIsSlab()) {
                List<CustomRepaymentDateRange> sortedRanges = new ArrayList<>(request.getLoan().getRepaymentDateRange());
                sortedRanges.sort(Comparator.comparing(CustomRepaymentDateRange::getRepaymentDate));
                request.getLoan().setRepaymentDateRange(sortedRanges);
                LocalDate startDate = LocalDate.parse(businessData.getDate());
                LocalDate endDate = loanRepaymentScheduleService.calculateLoanEndDate(startDate,
                        request.getLoan().getTenorValue(),
                        request.getLoan().getTenorPeriod().name());
                List<String> errors = CustomDateRangeValidationUtil.validate(request.getLoan(), request.getLoan().getIsSlab(), startDate, endDate);
                if (!errors.isEmpty()) {
                    throw new BadRequestException("Invalid customer repayment " + errors);
                }
            }

            if (request.getLoan().getIsLoanContract()) {
                if (creditLineId == null) {
                    throw new BadRequestException("Credit Line Id cannot be null. Credit line Id required for loan contract booking");
                }
                LoanModel globalCreditLine = loanRepository.findByLoanId(creditLineId)
                        .orElseThrow(() -> new NotFoundException("Credit Line with Loan Id [" + creditLineId + "] not found"));
                // Query the loan account to compute sum of all loan amount the customer still owes
                BigDecimal sumOfContracts = commonUtil.getSumOfLoanContractsByCreditLine(creditLineId);

                if (sumOfContracts.add(request.getLoan().getPrincipal()).compareTo(globalCreditLine.getPrincipal()) > 0) {
                    throw new BadRequestException("Approved Global credit Limit for credit line [" + creditLineId + "] exceeded.");
                }

                if (globalCreditLine.getTenorValue() > 0 || globalCreditLine.getCustomTenor() > 0) {
                    globalCreditLineLoanTenorDuration = globalCreditLine.getTenorValue() > 0 ? getTotalNumberOfDays(globalCreditLine.getTenorValue(), globalCreditLine.getTenorPeriod()).intValue() :
                            request.getLoan().getTenorValue() * convertCustomTenorToDays(globalCreditLine.getCustomTenorDuration());
                    loanContractTenorDuration = Integer.parseInt(request.getLoan().getCustomTenor()) > 0 ? getTotalNumberOfDays(request.getLoan().getTenorValue(), request.getLoan().getTenorPeriod()).intValue() :
                            Integer.parseInt(request.getLoan().getCustomTenor()) * convertCustomTenorToDays(request.getLoan().getCustomTenorDuration());
                }

                if (loanContractTenorDuration.compareTo(globalCreditLineLoanTenorDuration) > 0) {
                    throw new BadRequestException("Loan Contract Tenor period cannot be longer than the set Tenor on global credit Line");
                }
            }

            CommonUtil.validateCustomerKYCProfile(request, customerProfileRetrieverService);

            //retrieving the product to validate all the product related checks before creating the loan
            try {
                product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
                if (LoanBookingChannel.SMART_ADAPTER.equals(request.getLoan().getLoanBookingChannel())) {
                    List<ChargeRequestDto> derivedCharges =
                            chargeUtilityService.buildDisbursementCharges(product);
                    log.info("Derived charges payload: {}", objectMapper.writeValueAsString(derivedCharges));
                    if (request.getCharges() == null) {
                        request.setCharges(new ArrayList<>());
                    }
                    request.getCharges().addAll(derivedCharges);
                }

//                boolean isValidationSuccess = commonUtil.validatePortfolioLimit(product, request.getLoan(), false);
                boolean isValidationSuccess = commonUtil.validatePortfolio(product, request.getLoan(), false);

                if (!isValidationSuccess) {
                    throw new BadRequestException("The booked loans exceed the portfolio limit. Please try with smaller principal amounts.");
                }
//                BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY, "Bearer " + token);

                if (request.getLoan().getLoanRequestType().equals(LoanRequestType.BOOKING)
                        && !commonUtil.isInternalAccount(request.getLoan().getAcctNo(), request.getLoan().getDisbursementAccountSource())) {
                    BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(request.getLoan().getCustomerId(), "Bearer " + token, CUSTOMER_CATEGORY);
                    commonUtil.customerWithinAllowedObligorLimit(
                            request.getLoan(), obligorLimit, !request.getLoan().getLoanRequestType().equals(LoanRequestType.RESTRUCTURING));
                }

            } catch (Exception e) {
                log.info("CorporateLoanService | createLoanRequest | Exception: ", e);

                throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
            }

            // validate dates & percentages specified for disbursement tranches
//            validateDisbursementTranchesInputs(request);


            //TODO: Should be removed as soon as Kayode implements the email field on the frontend and begins to send email address(es) for email notifications
            // This fetches customer's email from customer-management.
            List<String> notificationEmails = commonUtil.getCustomerNotificationEmailAddresses(request);

            //check if the loan amount is within the product minimum and maximum loan principal
            if (isPrincipalAmountWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
                //check if the loan tenor is within the product minimum and maximum loan tenor
                if (isLoanTenorWithinProductMinAndMax(request.getLoan(), product)) {
                    LoanRequestModel loanRequestModel = modelMapper.map(request.getLoan(), LoanRequestModel.class);
                    loanRequestModel.setTranches(null);
                    loanRequestModel.setChannel(
                            Optional.ofNullable(request.getLoan())
                                    .map(LoanDto::getLoanBookingChannel)
                                    .map(Object::toString)
                                    .orElse(null)
                    );
                    loanRequestModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(request.getLoan().getTenorPeriod())));
                    loanRequestModel.setTranchedDisbursementEnabled(request.getLoan().isTranchedDisbursementEnabled());
                    loanRequestModel.setSuperUser(userProfile.getIs_superuser());
                    loanRequestModel.setLoanAccount(null);
                    loanRequestModel.setIsLoanDraft(false);
                    loanRequestModel.setEmails(mapper.writeValueAsString(notificationEmails));
                    loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
                    loanRequestModel.setIsLoanRequest(true);
                    loanRequestModel.setIsLoanRecord(false);
                    loanRequestModel.setCreditLineId(request.getLoan().getCreditLineId());
                    loanRequestModel.setProductName(product.getResponseData().getName());
                    loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
                    loanRequestModel.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                    Timestamp bookingDate = Timestamp.valueOf(LocalDate.parse(businessData.getDate()).atTime(LocalTime.now()));
                    loanRequestModel.setBookingDate(bookingDate);
                    loanRequestModel.setProductCategoryName(product.getResponseData().getProductCategoryName());
                    loanRequestModel.setProductTypeName(product.getResponseData().getProductTypeName());

                    loanRequestModel.setPreviousPrincipal(request.getLoan().getPrincipal());
                    loanRequestModel.setDisburseMethod(request.getLoan().getDisburseMethod());

                    loanRequestModel.setLoanId(null);
                    loanRequestModel.setLoanRequestType(request.getLoan().getIsCreditLine() ? LoanRequestType.CREDIT_LINE : request.getLoan().getLoanRequestType());
                    loanRequestModel.setCreditLine(request.getLoan().getIsCreditLine());
                    loanRequestModel.setLoanContract(request.getLoan().getIsLoanContract());
                    loanRequestModel.setBaseInterestRate(request.getLoan().getBaseInterestRate() == null ? BigDecimal.ZERO : request.getLoan().getBaseInterestRate());
                    loanRequestModel.setInterestRateSpread(request.getLoan().getInterestRateSpread() == null ? BigDecimal.ZERO : request.getLoan().getInterestRateSpread());
                    loanRequestModel.setInterestRateType(request.getLoan().getInterestRateType() == null ? InterestRateTypeEnum.FIXED : request.getLoan().getInterestRateType());
                    if (request.getLoan().getInterestRate().compareTo(BigDecimal.ZERO) <= 0)
                        loanRequestModel.setInterestRate(computeLoanInterestRate(request.getLoan()));

                    // Set grace period from product configuration
                    if (product.getResponseData().getChargeAndTaxResponse() != null
                            && product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue() > 0) {
                        loanRequestModel.setIsGraceReq(true);
                        loanRequestModel.setGracePeriod(product.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure());
                        loanRequestModel.setGraceValue(product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue());
                    } else {
                        loanRequestModel.setIsGraceReq(false);
                    }

                    if (request.getLoan().getAcctNo() != null) {
                        AccountRetrieverResponseDto.AccountValue accountValue = commonUtil.getCustomerBranchCodeAndValidateAccountNumber(request.getLoan().getDisbursementAccountSource(), request.getLoan().getAcctNo(), loanRequestModel.getCustomerId());
                        loanRequestModel.setCustomerBranch(CommonUtil.resolveBranchCodeFromAccount(
                                request.getLoan().getAcctNo(), accountValue, commonUtil, log));
                        loanRequestModel.setBvn(accountValue.getBvn());
                    }

                    loanRequestModel.setApplicationStage(LoanActivityState.INITIATED);
                    loanRequestModel.setDisbursementAccountSource(request.getLoan().getDisbursementAccountSource());

                    loanRequestModel.setCustomerCategory(
                            request.getLoan().getCustomerCategory() != null && !request.getLoan().getCustomerCategory().isBlank()
                                    ? request.getLoan().getCustomerCategory()
                                    : CUSTOMER_CATEGORY
                    );

                    commonUtil.updateGateKeeperFields(userProfile, loanRequestModel);

                    // if this field has a value then that means the fees have been modified on the front-end,
                    // so we should apply the new fees provided and not the ones defined on the product.
                    if (request.getCharges() == null)
                        loanRequestModel.setApplyDefaultProductFees(true);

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

                    commonUtil.validateEquityContribution(product, request.getLoan(), loanRequestModel);

                    if (request.getLoan().getInterestValueEffectiveDate().equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
                        loanRequestModel.setInterestValueScheduledDate(request.getLoan().getInterestValueScheduledDate());
                    } else if (request.getLoan().getDisburseMethod().equals(DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)) {
                        loanRequestModel.setInterestValueScheduledDate(request.getLoan().getDisburseDate());
                    } else {
                        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                        LocalDate localDate = LocalDate.parse(businessData.getDate(), formatter);
                        Timestamp timestamp = Timestamp.valueOf(localDate.atStartOfDay());
                        loanRequestModel.setInterestValueScheduledDate(timestamp);
                    }
                    try {
                        setPenaltyOnLoan(product.getResponseData(), loanRequestModel);
                        loanRequest = loanRequestRepository.save(loanRequestModel);
//                        formulateAndPersistTranches(request, loanRequest);
                        loanTranchePersistenceService.formulateAndPersistTranches(request, loanRequest);

                        if (request.getCharges() != null && !request.getCharges().isEmpty()) {
                            CommonUtil.validateChargeTaxes(request.getCharges(), product.getResponseData().getCode());
                            List<ChargeResponseDto> persistedCharges = chargeService.createChargesInBulkByLoanId(
                                    request.getCharges(),
                                    loanRequest.getRequestId(),
                                    true,
                                    LoanRequestType.RESTRUCTURING.equals(request.getLoan().getLoanRequestType())
                                            ? AccountEventEnum.Restructuring
                                            : AccountEventEnum.Disbursement
                            );
                            loanTranchePersistenceService.allocateAndPersistChargeTaxSnapshots(loanRequest, persistedCharges);
                        }
                        loanResponse = commonUtil.getLoanResponseBodyDto(loanRequest, false);
                        if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                            List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanRequest.getRequestId());
                            loanResponse.setCollaterals(collaterals);
                        }
                        if (request.getAdditionalFacilityDetails() != null) {
                            AdditionalFacilityDetailsModel facilityDetailsModel = commonUtil.associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), loanRequest.getRequestId());
                            loanResponse.setAdditionalFacilityDetails(facilityDetailsModel);
                        }
                    } catch (BadRequestException e) {
                        log.info("CorporateLoanService | createLoan | Exception: ", e);
                        throw e;
                    } catch (Exception e) {
                        log.info("CorporateLoanService | createLoan | Oops! Something went wrong. Contact system administrator: " + e.getLocalizedMessage());
                        e.printStackTrace();
                        throw new InternalErrorException(e.getLocalizedMessage());
                    }
                    // Generate & persist in-app notification event and send email notifications to reviewers/approvers
                    inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.NEW_LOAN_REQUEST_EVENT,
                            false, loanRequest.getRequestId());
                    emailNotificationService.sendNewLoanRequestsEmailNotification(loanRequest);
                    return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
                } else {
                    log.error("CorporateLoanService | createLoanRequest | Loan tenor is outside the range of the product minimum and the product maximum");
                    throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
                }
            } else {
                log.error("CorporateLoanService | createLoanRequest | Loan amount is outside the range of the product minimum and the product maximum");
                throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
            }
        } catch (BadRequestException exception) {
            throw exception;
        } catch (Exception exception) {
            log.error("CorporateLoanService | createLoanRequest | error ", exception.getLocalizedMessage());
            throw new InternalErrorException("error: " + exception.getLocalizedMessage());
        }
    }


    private void setPenaltyOnLoan(ProductResponseDto.ProductDataDto productDataDto, LoanRequestModel loanRequestModel) {
        if (productDataDto.isHasPenalty() && productDataDto.getChargeAndTaxResponse() != null) {
            loanRequestModel.setPenalInterest(BigDecimal.valueOf(productDataDto.getChargeAndTaxResponse().getInterestRate()));
        } else {
            loanRequestModel.setPenalInterest(BigDecimal.ZERO);
        }
    }

    private void formulateAndPersistTranches(RequestBodyWrapperDto request, LoanRequestModel loanRequest) {
        if (request.getLoan().isTranchedDisbursementEnabled() && (request.getLoan().getDisbursementTranches() != null
                || !request.getLoan().getDisbursementTranches().isEmpty()) && !request.getLoan().getIsCreditLine()) {
            Collection<LoanTranchModel> loanTranchModels = formulateLoanTranchModels(request, loanRequest);
            if (loanTranchModels != null) {
                loanTranchRepository.saveAll(loanTranchModels);
            }
        }
    }

    private Collection<LoanTranchModel> formulateLoanTranchModels(RequestBodyWrapperDto request, LoanRequestModel loanRequest) {
        Integer tranchId = 1;
        Integer maxPercent = 100;
        Collection<LoanTranchModel> loanTranchRequestModels = new HashSet<>();
        UserProfileDto userProfile = getCurrentUserProfile();

        for (LoanDto.DisbursementTranche tranch : request.getLoan().getDisbursementTranches()) {
            Double tranchPercent = tranch.getPercentage().doubleValue() / maxPercent.doubleValue();

            LoanTranchModel tranchModel = new LoanTranchModel();
            tranchModel.setRequestId(loanRequest.getRequestId());
            tranchModel.setTranchId(tranchId);
            tranchModel.setAmount(loanRequest.getPrincipal().multiply(BigDecimal.valueOf(tranchPercent)));
            tranchModel.setApplicableTranchMethod(loanRequest.getApplicableTranchMethod());
            tranchModel.setDisburseMethod(loanRequest.getDisburseMethod());
            tranchModel.setScheduledDisbursementDate(tranch.getScheduledDisbursementDate() != null ? tranch.getScheduledDisbursementDate().toLocalDateTime() : null);
            tranchModel.setPercentage(tranch.getPercentage());
            tranchModel.setTranchTenorValue(tranch.getTrancheTenorValue());
            tranchModel.setTranchTenorPeriod(tranch.getTrancheTenorPeriod());
            tranchModel.setTranchStatus(LoanStatus.PENDING_APPROVAL);
            tranchModel.setDisbursementStatus(DisbursementStatusEnum.PENDING);
            tranchModel.setTranchFrequency(tranch.getTrancheFrequency());
            tranchModel.setCustomTranchIntervalPeriod(tranch.getCustomTrancheIntervalPeriod());
            tranchModel.setCustomTranchIntervalValue(tranch.getCustomTrancheIntervalValue());
            tranchModel.setCreatedBy(userProfile.getFirstname());
            tranchModel.setCreatedById(userProfile.getId());
            tranchModel.setDateCreated(LocalDateTime.now());
            loanTranchRequestModels.add(tranchModel);
            tranchId++;
        }
        return loanTranchRequestModels;
    }

    @Transactional
    public ResponseBodyWrapperDto<LoanResponseBodyDto> adHocTrancheAdditionToLoan(TrancheRequest trancheRequest) throws JsonProcessingException {

        String accountNo;
        UserProfileDto userProfile = getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanResponseBodyDto loanResponseBody;
        Optional<LoanModel> loanModelOptional;

        final UUID loanId = trancheRequest.getLoanId();
        LoanModel loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("No loan with loan id: " + loanId + " found"));
        accountNo = loan.getAcctNo();

        String branchCode = "HQ";
        if (userProfile != null && userProfile.getBranch_code().size() > 0) {
            branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
        }

        if (!TranchMethodEnum.AdhocTranche.equals(loan.getApplicableTranchMethod())) {
            throw new BadRequestException("Tranch can only be added adhoc loans");
        }

        try {
            List<LoanTranchModel> loanTranchModels = loanTranchRepository.findAllByLoanId(loanId);
            Double totalExistingTrancheAllocationAmount = 0.00;
            if (loanTranchModels != null) {
                totalExistingTrancheAllocationAmount += loanTranchModels.stream()
                        .mapToDouble(tranch -> tranch.getAmount().doubleValue())
                        .sum();
            }

            Double newTotalTranchAllocationAmount = totalExistingTrancheAllocationAmount + trancheRequest.getNewTrancheAmount().doubleValue();
            if (newTotalTranchAllocationAmount.compareTo(loan.getPrincipal().doubleValue()) > 0) {
                log.info("CorporateLoanService | addAdHocTrancheToLoan | Total tranche allocations (of {}. {}) cannot be more than the approved Loan Principal (of {}. {})",
                        loan.getCurrency(), totalExistingTrancheAllocationAmount, loan.getCurrency(), loan.getPrincipal());
                throw new BadRequestException(String.format("Total tranche allocations (of %s. %s) cannot be more than the approved Loan Principal (of %s. %s)",
                        loan.getCurrency(), totalExistingTrancheAllocationAmount, loan.getCurrency(), loan.getPrincipal()));
            }

            // create a tranch request in loan_management-requests for review & approval by checker.
            LoanRequestModel loanTranchRequest = new LoanRequestModel();
            BeanUtils.copyProperties(loan, loanTranchRequest);
            loanTranchRequest.setTranches(null);
            loanTranchRequest.setPrincipal(trancheRequest.getNewTrancheAmount());
            loanTranchRequest.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanTranchRequest.setDisburseAmount(null);
            loanTranchRequest.setTenorPeriod(trancheRequest.getNewTrancheTenor());
            loanTranchRequest.setTenorValue(trancheRequest.getNewTrancheValue());
            loanTranchRequest.setStatus(LoanStatus.PENDING_APPROVAL);
            loanTranchRequest.setInitiatorBranch(null);
            loanTranchRequest.setRequestId(null);
            loanTranchRequest.setReviewer(null);
            loanTranchRequest.setReviewedDate(null);
            loanTranchRequest.setReviewerBranch(null);
            loanTranchRequest.setReviewerComment(null);
            loanTranchRequest.setDisburseDate(null);
            loanTranchRequest.setCreatedBy(userProfile.getUsername());
            loanTranchRequest.setCreatedById(userProfile.getId());
            loanTranchRequest.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
            loanTranchRequest.setLoanRequestType(LoanRequestType.TRANCH_ADDITION);
            loanTranchRequest.setRequestStatus(RequestStatusEnum.ACTIVE);
            loanTranchRequest.setIsLoanRequest(true);
            loanTranchRequest.setInitiatorBranch(branchCode);
            loanTranchRequest.setSuperUser(userProfile.getIs_superuser());
            loanTranchRequest.setStaff(userProfile.getIs_staff());
            loanTranchRequest.setApplicableTranchMethod(TranchMethodEnum.AdhocTranche);
            loanTranchRequest = loanRequestRepository.save(loanTranchRequest);

            if (Boolean.TRUE.equals(userProfile.getIs_superuser())) {
                // Is super user. Approve the request - approve the tranch and add it into the tranches table.
                Integer tranchId = 1;
                if (loanTranchModels != null) {
                    Optional<Integer> maxTranchId = loanTranchModels.stream()
                            .map(LoanTranchModel::getTranchId)
                            .max(Comparator.naturalOrder());
                    if (maxTranchId.isPresent()) {
                        tranchId = maxTranchId.get() + 1;
                    }
                }

                BigDecimal tranchPercentValue = loanTranchRequest.getPrincipal()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(loan.getPrincipal(), 2, RoundingMode.HALF_UP);
                LoanTranchModel tranchModel = new LoanTranchModel();
                tranchModel.setLoanId(loanId);
                tranchModel.setApplicableTranchMethod(loanTranchRequest.getApplicableTranchMethod());
                tranchModel.setDateCreated(LocalDateTime.now());
                tranchModel.setDisburseMethod(loanTranchRequest.getDisburseMethod());
                tranchModel.setCreatedBy(userProfile.getUsername());
                tranchModel.setCreatedById(userProfile.getId());
                tranchModel.setAmount(loanTranchRequest.getPrincipal());
                tranchModel.setPercentage(tranchPercentValue);
                tranchModel.setTranchId(tranchId);
                tranchModel.setDisbursed(false);
                tranchModel.setTranchTenorPeriod(loanTranchRequest.getTenorPeriod());
                tranchModel.setTranchTenorValue(loanTranchRequest.getTenorValue());
                tranchModel.setDisbursementStatus(DisbursementStatusEnum.PENDING);
                tranchModel.setTranchStatus(LoanStatus.APPROVED);
                tranchModel.setCreatedBy(userProfile.getUsername());
                tranchModel.setCreatedById(userProfile.getId());
                tranchModel.setDateCreated(LocalDateTime.now());
                tranchModel.setRequestId(loanTranchRequest.getRequestId());
                tranchModel.setScheduledDisbursementDate(LocalDateTime.now());
                tranchModel.setTranchId(tranchId);
                tranchModel.setDisbursed(false);
                tranchModel.setReviewerComment("Superuser approval");

                loanTranchRequest.setReviewerBranch(branchCode);
                loanTranchRequest.setReviewerComment("Superuser approval");
                loanTranchRequest.setStatus(LoanStatus.APPROVED);
                loanTranchRequest.setIsLoanRequest(true);
                loanTranchRequest.setIsLoanRecord(true);
                loanTranchRequest.setReviewedById(userProfile.getId());
                loanTranchRequest.setReviewedBy(userProfile.getUsername());
                loanTranchRequest.setApplicationStage(LoanActivityState.APPROVED);
                loanTranchRequest.setReviewedDate(Timestamp.valueOf(LocalDateTime.now()));
                loanTranchRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
                loanTranchRequest.setTranches(singleton(tranchModel));

                loanDisbursementService.disburseLoanToCustomer(loanTranchRequest, singleton(tranchModel), loanMap, new AuditMetaInfoDto());

                loanModelOptional = loanRepository.findById(loanId);
                loan = loanModelOptional.isEmpty() ? null : loanModelOptional.get();
                loanResponseBody = commonUtil.getLoanResponseBodyDto(loan, false);

                commonUtil.logLoanActivities(loanId, "DISBURSED", loanResponseBody.getLoanTypeName() + " addition tranch approved and disbursed by " + userProfile.getFirstname(), userProfile, "PERFORMING", loanActivityRepository);
                try {
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "adhoc tranch approval & disbursement", "",
                            "", "", loanResponseBody.getLoanAccount(), loanTranchRequest.getPrincipal().toString(),
                            loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(), httpServletRequest);
                } catch (Exception e) {
                    log.error("Error while populating audit log: {}", e.getMessage());
                }
            } else {
                loanResponseBody = commonUtil.getLoanResponseBodyDto(loanTranchRequest, false);
                try {
                    commonUtil.logLoanActivities(loanId, "INITIATED", "Tranch Addition initiated by " + userProfile.getFirstname(), userProfile, "APPROVAL", loanActivityRepository);
                } catch (Exception e) {
                    log.error("Error while populating audit log: {}", e.getMessage());
                }
                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
            }
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "",
                    startTime, "New Adhoc Tranche", loanMap.toString(),
                    "", "", loan.getLoanAccount(), trancheRequest.getNewTrancheAmount().toString(),
                    loan.getProductName(), loan.getCustomerNumber(), accountNo, httpServletRequest);
            throw new InternalErrorException("Exception occurred while adding an adhoc tranche to the loan: " + loan.getLoanId() + ". Exception details: " + e.getLocalizedMessage());
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
    }

    public ResponseBodyWrapperDto<DisbursementTrancheResponseDto> getAllTranchesByLoanId(UUID loanId, boolean isRequest) {
        DisbursementTrancheResponseDto trancheResponse = new DisbursementTrancheResponseDto();
        if (loanId != null) {
            trancheResponse = commonUtil.formulateDisbursementTrancheResponse(loanId, isRequest);
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), trancheResponse);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> getAllLoansByProductId(UUID productId, String primaryAccountNo) {

        List<LoanModel> activeCreditLines = loanRepository.findAllByProductIdAndAcctNoAndIsCreditLineAndStatusIn(productId, primaryAccountNo, true, Arrays.asList(LoanStatus.APPROVED, LoanStatus.DISBURSED));
        List<LoanResponseBodyDto> creditLineResponse = activeCreditLines.stream()
                .map(existingLoan -> commonUtil.getLoanResponseBodyDto(existingLoan, false)).collect(Collectors.toList());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), creditLineResponse);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> confirmTranchAdditionApprovalAction(TranchCheckerRequestDto request) {
        mapper.registerModule(new JavaTimeModule());
        LoanResponseBodyDto loanResponseBody = new LoanResponseBodyDto();
        String branchCode = "HQ";
        UserProfileDto userProfile = getCurrentUserProfile();

        final UUID tranchRequestId = request.getTranchRequestId();
        final UUID loanId;
        LoanModel loan = null;
        LoanRequestModel loanTranchRequest = null;
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        Optional<LoanModel> loanModelOptional;
        Boolean isTranchApprovedAndDisbursed = Boolean.FALSE;

        try {
            if (userProfile != null && userProfile.getBranch_code().size() > 0) {
                branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
            }

            loanTranchRequest = loanRequestRepository.findByRequestIdAndLoanRequestTypeAndApplicationStage(tranchRequestId,
                    LoanRequestType.TRANCH_ADDITION, LoanActivityState.IN_REVIEW).orElseThrow(
                    () -> new NotFoundException("No Tranch Addition request with requestId " + tranchRequestId
                            + " and Application State[IN_REVIEW] found"));

            loanId = loanTranchRequest.getLoanId();
            loan = loanRepository.findById(loanId)
                    .orElseThrow(() -> new NotFoundException("No loan with loan id: " + loanId + " found for Tranch Addition request with requestId: " + tranchRequestId));

            List<LoanTranchModel> loanTranchModels = loanTranchRepository.findAllByLoanId(loanId);
            Integer tranchId = 1;
            if (loanTranchModels != null) {
                Optional<Integer> maxTranchId = loanTranchModels.stream()
                        .map(LoanTranchModel::getTranchId)
                        .max(Comparator.naturalOrder());
                if (maxTranchId.isPresent()) {
                    tranchId = maxTranchId.get() + 1;
                }
            }

            BigDecimal tranchPercentValue = loanTranchRequest.getPrincipal()
                    .multiply(BigDecimal.valueOf(100))
                    .divide(loan.getPrincipal(), 2, RoundingMode.HALF_UP);
            LoanTranchModel tranchModel = new LoanTranchModel();
            tranchModel.setLoanId(loanId);
            tranchModel.setApplicableTranchMethod(loanTranchRequest.getApplicableTranchMethod());
            tranchModel.setDateCreated(LocalDateTime.now());
            tranchModel.setDisburseMethod(loanTranchRequest.getDisburseMethod());
            tranchModel.setCreatedBy(userProfile.getUsername());
            tranchModel.setCreatedById(userProfile.getId());
            tranchModel.setAmount(loanTranchRequest.getPrincipal());
            tranchModel.setPercentage(tranchPercentValue);
            tranchModel.setTranchId(tranchId);
            tranchModel.setDisbursed(false);
            tranchModel.setTranchTenorPeriod(loanTranchRequest.getTenorPeriod());
            tranchModel.setTranchTenorValue(loanTranchRequest.getTenorValue());
            tranchModel.setDisbursementStatus(DisbursementStatusEnum.PENDING);
            tranchModel.setReviewerComment(request.getApproverComment());
            tranchModel.setTranchStatus(request.getTranchStatus());
            tranchModel.setRequestId(loanTranchRequest.getRequestId());
            if (LoanStatus.APPROVED.equals(loanTranchRequest.getStatus())) {
                tranchModel.setScheduledDisbursementDate(LocalDateTime.now());
            }

            loanTranchRequest.setReviewedBy(userProfile.getUsername());
            loanTranchRequest.setReviewedById(userProfile.getId());
            loanTranchRequest.setReviewedBy(userProfile.getFirstname() + " " + userProfile.getLastname());
            loanTranchRequest.setReviewedDate(Timestamp.valueOf(LocalDateTime.now()));
            loanTranchRequest.setReviewerBranch(branchCode);
            loanTranchRequest.setStatus(request.getTranchStatus());
            loanTranchRequest.setReviewerComment(request.getApproverComment());
            loanTranchRequest.setLastModifiedBy(userProfile.getUsername());
            loanTranchRequest.setLastModifiedById(userProfile.getId());
            loanTranchRequest.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
            loanTranchRequest.setReviewerBranch(branchCode);
            loanTranchRequest.setIsLoanRequest(true);
            loanTranchRequest.setIsLoanRecord(true);
            loanTranchRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
            loanTranchRequest.setTranches(singleton(tranchModel));

            if (LoanStatus.APPROVED.equals(request.getTranchStatus())) {

                loanDisbursementService.disburseLoanToCustomer(loanTranchRequest, singleton(tranchModel), loanMap, new AuditMetaInfoDto());

                loanModelOptional = loanRepository.findById(loanId);
                loan = loanModelOptional.isEmpty() ? null : loanModelOptional.get();
                loanResponseBody = commonUtil.getLoanResponseBodyDto(loan, false);
                isTranchApprovedAndDisbursed = Boolean.TRUE;
            } else {
                loanTranchRequest = loanRequestRepository.save(loanTranchRequest);
                loanResponseBody = commonUtil.getLoanResponseBodyDto(loanTranchRequest, false);
            }

        } catch (Exception exception) {
            log.error("Error occurred while executing this request to approve tranch addition. Error details: "
                    + exception.getLocalizedMessage());
            throw new InternalErrorException(exception.getLocalizedMessage());
        }
        if (isTranchApprovedAndDisbursed) {
            commonUtil.logLoanActivities(loanId, "DISBURSED", loanResponseBody.getLoanTypeName() + " addition tranch approved and disbursed by " + userProfile.getFirstname(), userProfile, "PERFORMING", loanActivityRepository);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "adhoc tranch approval & disbursement", "",
                    "", "", loanResponseBody.getLoanAccount(), loanTranchRequest.getPrincipal().toString(),
                    loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(), httpServletRequest);
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
    }

    private void validateDisbursementTranchesInputs(RequestBodyWrapperDto request) {

        if (request.getLoan().isTranchedDisbursementEnabled()) {
            if (TranchMethodEnum.AdhocTranche.equals(request.getLoan().getApplicableTranchMethod())
                    && (request.getLoan().getDisbursementTranches() == null || request.getLoan().getDisbursementTranches().isEmpty())) {
                return;
            }

            if (disbursementMethodService.isDisbursementDateRequired(request.getLoan().getDisburseMethod()) &&
                    (request.getLoan().getDisburseDate()).compareTo(new Timestamp(System.currentTimeMillis())) < 0) {
                log.info("CorporateLoanService | createLoanRequest | Error: {} cannot be scheduled in the past!", request.getLoan().getDisburseMethod());
                throw new BadRequestException(request.getLoan().getDisburseMethod() + " cannot be scheduled in the past. Revise the disbursement dates and try again!");
            }

            // checks validation of trenches disbursement inputs
            Integer maxPercentage = 100;
            if (!TranchMethodEnum.AdhocTranche.equals(request.getLoan().getApplicableTranchMethod()) && request.getLoan().getDisbursementTranches() == null) {
                log.error("CorporateLoanService | createLoanRequest | Trenches Disbursement requires tranch amount (percentage) and disbursement dates to be specified!");
                throw new BadRequestException("Trenches Disbursement requires tranch amount (percentage) and disbursement dates to be specified!");
            }
            if (TranchMethodEnum.ScheduledEqualPercentage.equals(request.getLoan().getApplicableTranchMethod())) {
                LoanDto.DisbursementTranche firstAdHocTranche = request.getLoan().getDisbursementTranches().stream().findFirst().get();
                if (BigDecimal.valueOf(maxPercentage).remainder(firstAdHocTranche.getPercentage()).compareTo(BigDecimal.ZERO) != 0) {
                    log.error("CorporateLoanService | createLoanRequest | Tranche Percentage specified should not be an odd number.");
                    throw new BadRequestException("Trenches Disbursement requires principal percentages and disbursement dates to be specified!");
                }
            }

            BigDecimal numberOfDays = CommonUtil.getTotalNumberOfDays(
                    request.getLoan().getTenorValue(),
                    request.getLoan().getTenorPeriod()
            );

            request.getLoan().getDisbursementTranches()
                    .stream()
                    .forEach(disbursementTranche -> {
                        BigDecimal totalTrancheTenorDays = CommonUtil.getTotalNumberOfDays(
                                disbursementTranche.getTrancheTenorValue(),
                                disbursementTranche.getTrancheTenorPeriod()
                        );
                        if (totalTrancheTenorDays.intValue() > numberOfDays.intValue()) {
                            throw new BadRequestException("Tranche tenor period cannot exceed the loan tenor period.");
                        }
                    });

            LocalDate maxLoanTenorDate = LocalDate.now().plusDays(numberOfDays.longValue());
            // throw exception if schedule date falls out of the loan tenor period
            if (TranchMethodEnum.AdhocTranche.equals(request.getLoan().getApplicableTranchMethod()) ||
                    TranchMethodEnum.ScheduledStaggeredPercentage.equals(request.getLoan().getApplicableTranchMethod())) {
                if (request.getLoan().getDisbursementTranches().stream()
                        .filter(tranch -> !(request.getLoan().getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL) && tranch.getTranchId() == 1))
                        .anyMatch(tranch -> (tranch.getScheduledDisbursementDate() == null || tranch.getScheduledDisbursementDate().toLocalDateTime().toLocalDate().isAfter(maxLoanTenorDate)))) {
                    log.error("CorporateLoanService | createLoanRequest | All disbursements dates must be within the Loan Tenor Period!");
                    throw new BadRequestException("All disbursements dates must be within the Loan Tenor Period!");
                }
            }

            // throw exception if total percentage exceeds 100%
            if (TranchMethodEnum.ScheduledStaggeredPercentage.equals(request.getLoan().getApplicableTranchMethod())) {
                BigDecimal totalPercentage = request.getLoan().getDisbursementTranches().stream()
                        .map(LoanDto.DisbursementTranche::getPercentage)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (totalPercentage.compareTo(BigDecimal.valueOf(100)) > 0) {
                    log.error("CorporateLoanService | createLoanRequest | Total percentage for all configured disbursement tranches must not exceed 100%");
                    throw new BadRequestException("Total percentage for all configured disbursement tranches must not exceed 100%");
                }
            }
            // throw exception if equity amount exceeds the amount specified for the 1st trench disbursement.
            if (request.getLoan().getEquityContribution() != null) {
                LoanDto.DisbursementTranche firstDisbursementTranche = request.getLoan().getDisbursementTranches().stream().min(Comparator.comparing(LoanDto.DisbursementTranche::getTranchId)).get();
                BigDecimal firstTranchDisbursementAmount = request.getLoan().getPrincipal()
                        .multiply(firstDisbursementTranche.getPercentage())
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                BigDecimal equityContributionAmount = new BigDecimal(request.getLoan().getEquityContribution());
                if (firstTranchDisbursementAmount.compareTo(equityContributionAmount) < 0) {
                    log.error("CorporateLoanService | createLoanRequest | Equity contribution amount cannot be more than amount specified for the 1st Trench disbursement!");
                    throw new BadRequestException("Equity contribution amount cannot be more than amount specified for the 1st Trench disbursement!");
                }
            }
        }
    }

    @SneakyThrows
    private List<LoanAssetModel> associateCollateralsWithLoan(List<LoanAssetModel> collaterals, UUID loanRequestId) {
        log.info("LoanService | associateCollateralsWithLoan | RequestId: {} | Collateral Req Object: {}", loanRequestId, mapper.writeValueAsString(collaterals));
        List<LoanAssetModel> collateralResponse = new ArrayList<>();
        collaterals.forEach(collateral -> {
            collateral.setRequestId(loanRequestId);
            LoanAssetModel loanAssetModel = loanAssetRepository.save(collateral);
            collateralResponse.add(loanAssetModel);
        });
        log.info("LoanService | associateCollateralsWithLoan | RequestId: {} | Collateral Persisted Object: {}", loanRequestId, mapper.writeValueAsString(collateralResponse));
        return collateralResponse;
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanReview(UUID loanId) {

        UserProfileDto userProfile = getCurrentUserProfile();

        String token = CommonUtil.getCurrentUserToken();

        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel loanRequestModel = loanRequestRepository.findByRequestIdAndStatus(loanId, LoanStatus.PENDING_APPROVAL).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("No loan request with loan id: " + loanId + " found"));

        LoanResponseBodyDto loanResponseBody = new LoanResponseBodyDto();

        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);

        loanRequestModel.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setLastModifiedById(userProfile.getId());

        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

        auditMetaInfoDto.setLoanAmount(loanRequestModel.getPrincipal().toString());
        auditMetaInfoDto.setAccountNumber(loanRequestModel.getAcctNo());
        auditMetaInfoDto.setCustomerName(loanRequestModel.getCustomerName());
        auditMetaInfoDto.setLoanProductName(loanRequestModel.getProductName());

        loanRequestModel.setIsLoanRequest(true);
        if (loanRequestModel.getSuperUser()) {
            LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
            checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
            checkerRequestDto.setApproverComment("Superuser approval");

            commonUtil.logLoanActivities(loanId, "INITIATED", "Corporate loan booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

            loanResponseBody = initiateDisbursementAndApproval(loanRequestModel, checkerRequestDto, propConfigs, auditMetaInfoDto);

            try {
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "", startTime, "New Booking", "",
                        auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), loanResponseBody.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                        loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);
            } catch (JsonProcessingException e) {
                log.error("Error while populating audit log: {}", e.getMessage());
            }

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
        }

        LoanRequestModel result = loanRequestRepository.save(loanRequestModel);
        BeanUtils.copyProperties(commonUtil.getLoanResponseBodyDto(result, false), loanResponseBody);

        //Setup audit meta info
        auditMetaInfoDto.setLoanEntryInformation(loanResponseBody.getLoanAccount());

        try {
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "", startTime, "New Booking", "",
                    auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), loanResponseBody.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                    loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);
        } catch (JsonProcessingException e) {
            log.error("Error while populating audit log: {}", e.getMessage());
        }

        commonUtil.logLoanActivities(loanId, "INITIATED", "Corporate loan booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

        emailNotificationService.sendNewLoanRequestsEmailNotification(result);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoan(UUID loanId, RequestBodyWrapperDto request) {

        ProductResponseDto product = null;
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        try {
            mapper.registerModule(new JavaTimeModule());

            String token = CommonUtil.getCurrentUserToken();
            UserProfileDto userProfile = getCurrentUserProfile();

            tokenMap.put("ACCESS_TOKEN", token);
            LoanDto updatedLoan = request.getLoan();
            product = retrieveProductDetails.retrieveProductDetails(updatedLoan.getProductId());
            if (LoanRequestType.BOOKING.equals(updatedLoan.getLoanRequestType())
                    && !commonUtil.isInternalAccount(updatedLoan.getAcctNo(), updatedLoan.getDisbursementAccountSource())) {
                BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(request.getLoan().getCustomerId(), "Bearer " + token, CUSTOMER_CATEGORY);
                commonUtil.customerWithinAllowedObligorLimit(request.getLoan(), obligorLimit, true);
            }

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
            if (existingLoanRequestOptional.isPresent()) {
                existingLoanRequest = existingLoanRequestOptional.get();
                // Copy non-null properties from updatedLoan to existingLoan
                BeanUtils.copyProperties(updatedLoan, existingLoanRequest, getNullPropertyNames(updatedLoan));
                // Capture the current state of the existing loan before updates
                originalLoanDto = convertToLoanDto(existingLoanRequest);
                // validate dates & percentages specified for disbursement tranches
                validateDisbursementTranchesInputs(request);
            } else {
                existingLoan = existingLoanOptional.get();
                // Copy non-null properties from updatedLoan to existingLoan
                BeanUtils.copyProperties(updatedLoan, existingLoan, getNullPropertyNames(updatedLoan));
                // Capture the current state of the existing loan before updates
                originalLoanDto = convertToLoanDto(existingLoan);
            }

            if (updatedLoan.getPrincipal() != null && isPrincipalAmountWithinProductMinAndMax(updatedLoan, product.getResponseData())) {
                if (isLoanTenorWithinProductMinAndMax(updatedLoan, product)) {
                    boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(updatedLoan.getDisburseMethod());

                    if ((updatedLoan.getDisburseDate() == null || request.getLoan().getDisburseDate().toString().isEmpty()) && disbursementStatus) {
                        log.error("CorporateLoanService | updateLoan | Disbursement option selected requires disbursement date which is not provided!");

                        throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                    }

                    if (!product.getResponseData().getCurrency().equalsIgnoreCase(request.getLoan().getCurrency())) {
                        log.error("CorporateLoanService | updateLoan | The currency of the selected product does not match the provided currency.");
                        throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                    }
                    if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0) {
                        log.error("CorporateLoanService | updateLoan | The moratorium value must be greater than 0.");

                        throw new BadRequestException("The moratorium value must be greater than 0.");
                    }

                    //TODO: Should be removed as soon as Kayode implements the email field on the frontend and begins to send email address(es) for email notifications
                    // This fetches customer's email from customer-management.
                    List<String> notificationEmails = commonUtil.getCustomerNotificationEmailAddresses(request);

                    if (existingLoanRequestOptional.isPresent()) {
                        if (!existingLoanRequest.getApplicationStage().equals(LoanActivityState.APPROVED)) {
                            existingLoanRequest.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                            existingLoanRequest.setLastModifiedById(userProfile.getId());
                            existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
                            existingLoanRequest.setLoanAccount(null);
                            existingLoanRequest.setIsLoanDraft(false);
                            existingLoan.setEmails(mapper.writeValueAsString(notificationEmails));
                            existingLoanRequest.setProductName(product.getResponseData().getName());
                            existingLoanRequest.setLoanTypeId(product.getResponseData().getProductTypeId());
                            existingLoanRequest.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                            existingLoanRequest.setApplicationStage(LoanActivityState.IN_REVIEW);
                            existingLoanRequest.setBaseInterestRate(request.getLoan().getBaseInterestRate() == null ? BigDecimal.ZERO : request.getLoan().getBaseInterestRate());
                            existingLoanRequest.setInterestRateSpread(request.getLoan().getInterestRateSpread() == null ? BigDecimal.ZERO : request.getLoan().getInterestRateSpread());
                            existingLoanRequest.setInterestRateType(request.getLoan().getInterestRateType() == null ? InterestRateTypeEnum.FIXED : request.getLoan().getInterestRateType());
                            if (request.getLoan().getInterestRate().compareTo(BigDecimal.ZERO) <= 0)
                                existingLoanRequest.setInterestRate(computeLoanInterestRate(request.getLoan()));
                        }
                        // Log changed fields

                        ObjectNode changedValuesNode = commonUtil.getChangedFieldsV2(originalLoanDto, updatedLoan);
                        String changedValues = mapper.writeValueAsString(changedValuesNode);

                        existingLoanRequest.setChangedColumns(changedValues);
                        log.info("LoanService | updateLoan | Changed fields: {}", changedValues);

                        LoanRequestModel updateLoanRequest = loanRequestRepository.save(existingLoanRequest);
                        if (request.getCharges() != null && !request.getCharges().isEmpty()) {
                            chargeService.updateChargesInBulkByLoanId(request.getCharges(),
                                    updateLoanRequest.getRequestId(), true,
                                    LoanRequestType.RESTRUCTURING.equals(request.getLoan().getLoanRequestType()) ? AccountEventEnum.Restructuring : AccountEventEnum.Disbursement);
                        }
                        loanResponse = commonUtil.getLoanResponseBodyDto(updateLoanRequest, false);

                        if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {

                            //remove old resources
                            loanAssetRepository.findAllByRequestId(existingLoanRequest.getRequestId())
                                    .forEach(loanAsset -> loanAssetRepository.deleteById(loanAsset.getId()));

                            //create new resources
                            List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanResponse.getRequestId());
                            loanResponse.setCollaterals(collaterals);
                        }
                        if (request.getAdditionalFacilityDetails() != null) {
                            AdditionalFacilityDetailsModel additionalFacilityUpdate = updateAdditionalDetails(request.getAdditionalFacilityDetails(), additionalFacilityDetailsRepo, existingLoanRequest.getRequestId());
                            loanResponse.setAdditionalFacilityDetails(additionalFacilityUpdate);
                        }

                        List<LoanTranchModel> existingLoanTranches = loanTranchRepository.findAllByRequestId(existingLoanRequest.getRequestId());
                        if (existingLoanTranches != null) {
                            existingLoanTranches.forEach(tranch -> loanTranchRepository.deleteById(tranch.getId()));
                        }

                        formulateAndPersistTranches(request, existingLoanRequest);

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedValuesNode.get("newData")), mapper.writeValueAsString(changedValuesNode.get("oldData")), startTime, "update-loan-request", "",
                                "", "", existingLoanRequest.getLoanAccount(), existingLoanRequest.getPrincipal().toString(), existingLoanRequest.getProductName(), existingLoanRequest.getCustomerNumber(), existingLoanRequest.getAcctNo(), httpServletRequest);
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
                        } else if (existingLoan.getStatus().equals(LoanStatus.APPROVED)
                                && existingLoan.getDisburseMethod().equals(DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)) {
                            Collection<LoanTranchModel> tranches =
                                    commonUtil.approveAndUpdateTranches(existingLoanRequest);
                            loanTranchRepository.deleteAllByLoanId(existingLoan.getLoanId());

                            // TODO: delete & regenerate loan repayment schedules
                            if (tranches != null) {
                                Collection<LoanTranchModel> updatedTranches = tranches.stream()
                                        .map(tranch -> {
                                            tranch.setLoanId(loanId);
                                            return tranch;
                                        }).collect(Collectors.toSet());

                                loanTranchRepository.saveAll(updatedTranches);
                            }
                        }
                        // Log changed fields

                        ObjectNode changedValuesNode = commonUtil.getChangedFieldsV2(originalLoanDto, updatedLoan);
                        String changedValues = mapper.writeValueAsString(changedValuesNode);

                        existingLoan.setChangedColumns(changedValues);
                        log.info("LoanService | updateLoan | Changed fields: {}", changedValues);

                        loanResponse = commonUtil.getLoanResponseBodyDto(loanRepository.save(existingLoan), false);

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedValuesNode.get("newData")), mapper.writeValueAsString(changedValuesNode.get("oldData")), startTime, "update-loan", loanMap.toString(),
                                "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                        commonUtil.logLoanActivities(loanId, "MODIFIED", "Corporate loan updated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
                    }

                    return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

                } else {
                    log.error("CorporateLoanService | updateLoan | Loan tenor is outside the range of the product minimum and the product maximum.");
                    throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
                }
            } else {
                log.error("CorporateLoanService | updateLoan | Loan amount is outside the range of the product minimum and the product maximum.");

                throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
            }
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "update-loan", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(),
                    product == null ? "" : product.getResponseData().getName(), request.getLoan().getCustomerNumber(), request.getLoan().getAcctNo(), httpServletRequest);
            throw e;
        }
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> confirmLoanAction(LoanCheckerRequestDto request) {
        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        String lockKey = "transactionLock:" + request.getRequestId();
        String lockValue = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()); // Could also be a unique ID to identify the authorizer/thread
        long expireTime = Long.parseLong(propConfigs.getLockExpirationInSeconds()); // lock expiration time (seconds)

        boolean isLocked = acquireLock(lockKey, lockValue, expireTime, TimeUnit.SECONDS, redisTemplate);

        if (isLocked) {
            try {
                log.info(lockValue + " is reviewing this loan request: " + request.getRequestId());

                LoanRequestModel existingLoanRequest = loanRequestRepository.findByRequestIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(request.getRequestId(), LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, true)
                        .orElseThrow(() -> new NotFoundException("Loan request with Application State[IN_REVIEW] and request Id:" + request.getRequestId() + " not found"));

                String branchCode = "HQ";
                if (userProfile != null && userProfile.getBranch_code().size() > 0) {
                    branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
                }
                assert userProfile != null;
                existingLoanRequest.setReviewedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                existingLoanRequest.setReviewedById(userProfile.getId());
                existingLoanRequest.setReviewedDate(getCurrentTimestamp());
                existingLoanRequest.setReviewer(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                existingLoanRequest.setReviewerBranch(branchCode);

                //Set up audit meta info for audit logging
                AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
                auditMetaInfoDto.setCustomerName(existingLoanRequest.getCustomerName());
                auditMetaInfoDto.setAccountNumber(existingLoanRequest.getAcctNo());
                auditMetaInfoDto.setLoanAmount(existingLoanRequest.getPrincipal().toString());
                auditMetaInfoDto.setLoanProductName(existingLoanRequest.getProductName());

                if (request.getApprovalStatus().equals(LoanActivityState.IN_ISSUE)) {
                    existingLoanRequest.setApplicationStage(LoanActivityState.IN_ISSUE);
                    existingLoanRequest.setStatus(LoanStatus.CLOSED_REJECTED);
                    existingLoanRequest.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                    existingLoanRequest.setLastModifiedById(userProfile.getId());
                    existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
                    LoanRequestModel updatedLoanRequest = loanRequestRepository.save(existingLoanRequest);
                    // Generate & persist in-app notification event and send email notifications to borrower and innitiator
                    inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT,
                            false, existingLoanRequest.getRequestId());
                    emailNotificationService.sendEmailNotificationOnLoanRejectionAction(existingLoanRequest);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "", startTime, "Rejection of loan Booking", "",
                            auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), "", updatedLoanRequest.getPrincipal().toString(),
                            updatedLoanRequest.getProductName(), updatedLoanRequest.getCustomerNumber(), updatedLoanRequest.getAcctNo(), httpServletRequest);

                    LoanResponseBodyDto responseBodyDto = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);

                    List<LoanAssetModel> loanAssetList = loanAssetRepository.findAllByRequestId(updatedLoanRequest.getRequestId());

                    responseBodyDto.setCollaterals(loanAssetList);

                    return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseBodyDto);
                }

                /* If loan object is a credit line product then approve it without disbursement */
                if (existingLoanRequest.isCreditLine()) {
                    //
                    LoanRequestModel updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, token, propConfigs);
                    createLoanRecordWithoutDisbursement(updatedLoanRequest);
                    loanRequestRepository.save(updatedLoanRequest);
                    loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);

                    commonUtil.logLoanActivities(updatedLoanRequest.getRequestId(), "APPROVED",
                            "Corporate Credit Line Product " + updatedLoanRequest.getLoanRequestType().toString() + " reviewed by " + userProfile.getFirstname(),
                            userProfile, "PERFORMING", loanActivityRepository);
                } else {
                    loanResponse = initiateDisbursementAndApproval(existingLoanRequest, request, propConfigs, auditMetaInfoDto);
                }

                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "",
                        startTime, "New Booking", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(), loanResponse.getLoanAccount(), existingLoanRequest.getPrincipal().toString(),
                        existingLoanRequest.getProductName(), existingLoanRequest.getCustomerNumber(), existingLoanRequest.getAcctNo(), httpServletRequest);
            } finally {
                // Release the lock after processing
                releaseLock(lockKey, lockValue, redisTemplate);
            }
        } else {
            log.info(lockValue + " could not acquire the lock for loan request: " + request.getRequestId());
            throw new NotFoundException(lockValue + " could not acquire the lock for loan request: " + request.getRequestId());
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

    }

    public LoanResponseBodyDto initiateDisbursementAndApproval(LoanRequestModel existingLoanRequest,
                                                               LoanCheckerRequestDto request,
                                                               PropConfigs propConfigs, AuditMetaInfoDto auditMetaInfoDto) {
        UUID requestId = existingLoanRequest.getRequestId();
        LoanResponseBodyDto loanResponse;
        LoanRequestModel updatedLoanRequest;
        Collection<LoanTranchModel> tranches;

        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        // check if loan disbursement is set to disbursed on SCHEDULED_DISBURSEMENT_DATE or upon approval
        try {

            if (existingLoanRequest.getInitiateDisbursement() != null && !existingLoanRequest.getInitiateDisbursement()) {

                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, token, propConfigs);
                createLoanRecordWithoutDisbursement(updatedLoanRequest);
                loanRequestRepository.save(updatedLoanRequest);
                loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);
                sendLoanApprovalNotification(request, updatedLoanRequest);
                commonUtil.logLoanActivities(requestId, "APPROVED",
                        "Corporate loan " + updatedLoanRequest.getLoanRequestType().toString() + " reviewed by " + userProfile.getFirstname(),
                        userProfile, "PERFORMING", loanActivityRepository);

            } else if (shouldDeferApprovalDisbursement(existingLoanRequest)) {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, token, propConfigs);
                if (existingLoanRequest.getDisburseDate() != null) {
                    updatedLoanRequest.setDisburseDate(Timestamp.valueOf(existingLoanRequest.getDisburseDate().toString()));
                }
                tranches = commonUtil.approveAndUpdateTranches(updatedLoanRequest);
                updatedLoanRequest.setTranches(tranches);
                loanRequestRepository.save(updatedLoanRequest);
                loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);
                sendLoanApprovalNotification(request, updatedLoanRequest);
                commonUtil.logLoanActivities(requestId, "APPROVED", "Corporate loan booking reviewed by " + userProfile.getFirstname(), userProfile, "DISBURSEMENT", loanActivityRepository);
            } else {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), userProfile, existingLoanRequest, token, propConfigs);
                tranches = commonUtil.approveAndUpdateTranches(updatedLoanRequest);
                if (tranches != null && !tranches.isEmpty() && !updatedLoanRequest.isCreditLine()) {
                    tranches.stream().filter(tranch -> tranch.getTranchId() == 1)
                            .forEach((disbursement) -> disbursement.setScheduledDisbursementDate(LocalDateTime.now())); // update disbursement date to now()
                    updatedLoanRequest.setTranches(tranches);
                }

                if (request.getApprovalStatus().equals(LoanActivityState.APPROVED)) {
                    loanDisbursementService.disburseLoanToCustomer(updatedLoanRequest, tranches, loanMap, auditMetaInfoDto);
                }

                loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);
                if (loanMap.containsKey(MATURITY_DATE)) {
                    loanResponse.setLoanMaturityDate(Timestamp.valueOf(loanMap.getOrDefault(MATURITY_DATE, null)));
                }
                commonUtil.logLoanActivities(requestId, updatedLoanRequest.isCreditLine() ? "APPROVED" : "DISBURSED", loanResponse.getLoanTypeName() + (updatedLoanRequest.isCreditLine() ? " loan approved by " : " loan approved and disbursed by ") + userProfile.getFirstname(), userProfile, "PERFORMING", loanActivityRepository);
            }

            return loanResponse;
        } catch (Exception excep) {
            log.error("Exception occurred while approving loan request id: {} ", requestId);
            LoanRequestModel loanRequestModel = loanRequestRepository.findById(requestId).get();
            loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
            loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanRequestRepository.save(loanRequestModel);

            throw new InternalErrorException("An error occurred: " + excep.getLocalizedMessage());
        }
    }

    private boolean shouldDeferApprovalDisbursement(LoanRequestModel existingLoanRequest) {
        if (DisbursementMethodEnum.TRANCHE_DISBURSEMENT.equals(existingLoanRequest.getDisburseMethod())) {
            return true;
        }

        return disbursementMethodService.isDisbursementDateRequired(existingLoanRequest.getDisburseMethod())
                && existingLoanRequest.getDisburseDate() != null
                && existingLoanRequest.getDisburseDate().compareTo(Timestamp.valueOf(LocalDateTime.now())) > 0;
    }

    private LoanRequestModel changeLoanObjectStatusToApproved(LoanActivityState loanActivityState, String comment, UserProfileDto user, LoanRequestModel existingLoanRequest, String accessToken, PropConfigs propConfigs) {

        mapper.registerModule(new JavaTimeModule());
        String branchCode = "HQ";
        if (user.getBranch_code() != null && !user.getBranch_code().isEmpty()) {
            branchCode = extractBranchCode(user.getBranch_code().get(0));
        }

        String userFullname = String.format("%s %s", user.getFirstname(), user.getLastname());

        existingLoanRequest.setStatus(LoanStatus.CLOSED_REJECTED);
        existingLoanRequest.setLastModifiedBy(userFullname);
        existingLoanRequest.setLastModifiedById(user.getId());
        existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
        existingLoanRequest.setApplicationStage(loanActivityState);
        Optional<LoanRestructuring> loanRestructuring = null;
        if (existingLoanRequest.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING)) {
            loanRestructuring = loanRestructuringRepository.findByLoanRequestId(existingLoanRequest.getRequestId());
        }
        if (loanActivityState.equals(LoanActivityState.APPROVED)) {
            existingLoanRequest.setStatus(LoanStatus.APPROVED);
            existingLoanRequest.setReviewedBy(userFullname);
            existingLoanRequest.setReviewedById(user.getId());
            existingLoanRequest.setReviewedDate(getCurrentTimestamp());
            existingLoanRequest.setReviewerBranch(branchCode);
            existingLoanRequest.setReviewerComment(comment);
            if ((!existingLoanRequest.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING) && !existingLoanRequest.isCreditLine())
                    || (existingLoanRequest.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING) && Objects.requireNonNull(loanRestructuring).isPresent() && loanRestructuring.get().getGenerateAccount() != null && loanRestructuring.get().getGenerateAccount())) {
                String loanAccountNumber = generateUniqueLoanAccountNumber(existingLoanRequest, loanRequestRepository);

                List<LoanAssetModel> assets = loanAssetRepository.findAllByRequestId(existingLoanRequest.getRequestId());

                assets.stream()
                        .filter(LoanAssetModel::getIsCashCollateral)
                        .forEach(cashAsset -> lockInvestmentFunds(cashAsset, accessToken));

                existingLoanRequest.setLoanAccount(loanAccountNumber);
                AccountOpeningRequestDto accountOpeningRequestDto = commonUtil.formulateAccountOpeningRequest(existingLoanRequest, propConfigs);
                try {
                    log.info("CorporateLoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Request: {}", mapper.writeValueAsString(accountOpeningRequestDto));
                    AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(accountOpeningRequestDto, accessToken).getBody();
                    log.info("CorporateLoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Response: {}", mapper.writeValueAsString(accountOpeningResponse));
                } catch (Exception exception) {
                    log.error("CorporateLoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Exception: {}", exception.getLocalizedMessage());
                    throw new InternalErrorException("Error occurred: " + exception.getLocalizedMessage());
                }
            }
        }
        return existingLoanRequest;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> deleteLoan(UUID loanId) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel existingLoanRequest = loanRequestRepository.findByRequestIdAndRequestStatus(loanId, RequestStatusEnum.ACTIVE)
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
            existingLoanRequest.setIsLoanRequest(true);
            existingLoanRequest.setIsLoanRecord(false);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "delete-loan", loanMap.toString(),
                    "", "", existingLoanRequest.getLoanAccount(), existingLoanRequest.getPrincipal().toString(), existingLoanRequest.getProductName(), existingLoanRequest.getCustomerNumber(), existingLoanRequest.getAcctNo(), httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), null);
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "delete-loan", loanMap.toString(),
                    "", "", existingLoanRequest.getLoanAccount(), existingLoanRequest.getPrincipal().toString(), existingLoanRequest.getProductName(), existingLoanRequest.getCustomerName(), existingLoanRequest.getAcctNo(), httpServletRequest);
            throw new BadRequestException("Deletion denied! You cannot delete a loan that you did not initiate.");
        }
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrieveLoanByLoanId(UUID loanId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        if (loanRepository.findById(loanId).isEmpty() && loanRequestRepository.findById(loanId).isEmpty()) {
            throw new NotFoundException("Loan with loan id: " + loanId + " not found");
        }

        LoanResponseBodyDto loanResponse;
        Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
        if (loanOptional.isPresent()) {
            LoanModel loan = loanOptional.get();
            loanResponse = commonUtil.getLoanResponseBodyDto(loan, false);
            LoanRepaymentDto loanRepayment = loanOutstandingBalanceCalculator.formulateLoanRepaymentsDto(loan);
            loanResponse.setLoanRepayments(loanRepayment);
        } else if (loanRequestRepository.findByLoanId(loanId).stream().findAny().isPresent()) {
            loanResponse = commonUtil.getLoanResponseBodyDto(loanRequestRepository.findByLoanId(loanId).stream().findAny().get(), false);
        } else {
            throw new NotFoundException("Loan with loan id: " + loanId + " not found");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", "",
                "", "", loanResponse.getLoanAccount(), loanResponse.getLoan().getPrincipal().toString(), loanResponse.getProductName(), "", loanResponse.getLoan().getAcctNo(), httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> retrieveLoanByProductId(UUID productId) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> existingLoan = loanRepository.findByProductIdAndRequestStatusOrderByDateCreatedDesc(productId, RequestStatusEnum.ACTIVE)
                .stream().map(model -> {
                    LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(model, false);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", "",
                            "", "", model.getLoanAccount(), model.getPrincipal().toString(), model.getProductName(), model.getCustomerNumber(), model.getAcctNo(), httpServletRequest);

                    return loanResponse;
                }).toList();

        if (existingLoan.isEmpty()) {
            throw new NotFoundException("Loan with product id: " + productId + " not found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoan);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoanDraft(RequestBodyWrapperDraftDto request) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel draftLoan = toDraftEntity(request.getLoan());

        try {
            if (request.getLoan() != null && request.getLoan().getProductId() != null && !request.getLoan().getProductId().toString().isEmpty()) {

                ProductResponseDto product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
                LoanDto loanDto = commonUtil.toLoanDto(request.getLoan());
                if (LoanRequestType.BOOKING.equals(loanDto.getLoanRequestType())
                        && !commonUtil.isInternalAccount(loanDto.getAcctNo(), loanDto.getDisbursementAccountSource())) {
                    BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(request.getLoan().getCustomerId(), "Bearer " + token, CUSTOMER_CATEGORY);

                    RequestBodyWrapperDto requestDto = new RequestBodyWrapperDto();
                    BeanUtils.copyProperties(request, requestDto);

                    requestDto.setLoan(loanDto);

                    commonUtil.customerWithinAllowedObligorLimit(requestDto.getLoan(), obligorLimit, true);
                }

                draftLoan.setProductName(product.getResponseData().getName());
            }

            draftLoan.setApplicationStage(LoanActivityState.DRAFT);
            commonUtil.updateGateKeeperFields(userProfile, draftLoan);

            draftLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
            draftLoan.setIsLoanDraft(true);
            draftLoan.setIsLoanRequest(true);
            draftLoan.setLoanTypeName(LoanTypesEnum.CORPORATE.name());
            draftLoan.setStaff(userProfile.getIs_staff());
            draftLoan.setSuperUser(userProfile.getIs_superuser());
            draftLoan.setLoanAccount(null);

            draftLoan.setTransactionSubSource(4);
            draftLoan.setCustomerId(request.getLoan().getCustomerId());

            log.info("Customer id: {}", request.getLoan().getCustomerId());

            LoanRequestModel draft = loanRequestRepository.save(draftLoan);
            LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(draft, false);

            if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), draft.getRequestId());
                loanResponse.setCollaterals(collaterals);
            }

            if (request.getAdditionalFacilityDetails() != null) {
                AdditionalFacilityDetailsModel facilityDetailsModel = commonUtil.associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), draft.getRequestId());
                loanResponse.setAdditionalFacilityDetails(facilityDetailsModel);
            }

            commonUtil.logLoanActivities(draft.getRequestId(), "INITIATED", "Corporate loan draft initiated by " + userProfile.getFirstname(), userProfile, "UPDATE", loanActivityRepository);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "New Booking-draft", "",
                    "", "", draft.getLoanAccount(), request.getLoan().getPrincipal().toString(), draftLoan.getProductName(), "", request.getLoan().getAcctNo(), httpServletRequest);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "New Booking-draft", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId() != null ? request.getLoan().getProductId().toString() : "", "", request.getLoan().getAcctNo(), httpServletRequest);
            throw new InternalErrorException("Oops! Something went wrong. Contact the system administrator. Error: " + e.getMessage());
        }
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoanDraft(UUID loanId, RequestBodyWrapperDraftDto request) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Optional<LoanRequestModel> existingLoanOptional = loanRequestRepository.findByRequestIdAndRequestStatus(loanId, RequestStatusEnum.ACTIVE)
                .stream().findFirst();
        if (existingLoanOptional.isEmpty())
            throw new NotFoundException("Loan with Loan Id:" + loanId + " not found");
        LoanRequestModel existingLoan = existingLoanOptional.get();
        LoanRequestModel originalRecord = existingLoan;

        try {
            RequestBodyWrapperDto requestDto = mapper.convertValue(request, RequestBodyWrapperDto.class);
            LoanDto updatedLoanDto = mapper.convertValue(requestDto.getLoan(), LoanDto.class);
            if (LoanRequestType.BOOKING.equals(updatedLoanDto.getLoanRequestType())
                    && !commonUtil.isInternalAccount(updatedLoanDto.getAcctNo(), updatedLoanDto.getDisbursementAccountSource())) {
                BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(request.getLoan().getCustomerId(), "Bearer " + token, CUSTOMER_CATEGORY);
                commonUtil.customerWithinAllowedObligorLimit(requestDto.getLoan(), obligorLimit, true);
            }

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
            existingLoan.setLoanTypeName(LoanTypesEnum.CORPORATE.name());

            existingLoan.setLastModifiedDate(getCurrentTimestamp());
            existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            existingLoan.setLastModifiedById(userProfile.getId());
            existingLoan.setStaff(userProfile.getIs_staff());
            existingLoan.setEmails(mapper.writeValueAsString(request.getLoan().getEmails()));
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
            loanResponse = commonUtil.getLoanResponseBodyDto(draft, false);

            if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                //remove old resources
                loanAssetRepository.findAllByRequestId(draft.getRequestId())
                        .forEach(loanAsset -> loanAssetRepository.deleteById(loanAsset.getId()));

                //create new resources
                List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanResponse.getRequestId());
                loanResponse.setCollaterals(collaterals);
            }

            if (request.getAdditionalFacilityDetails() != null) {
                AdditionalFacilityDetailsModel facilityDetailsModel = commonUtil.associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), draft.getRequestId());
                loanResponse.setAdditionalFacilityDetails(facilityDetailsModel);
            }

            commonUtil.logLoanActivities(draft.getRequestId(), "MODIFIED", "Corporate loan draft updated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "New Booking-draft", "",
                    "", "", draft.getLoanAccount(), request.getLoan().getPrincipal().toString(), existingLoan.getProductName(), "", request.getLoan().getAcctNo(), httpServletRequest);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "New Booking-draft", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId() != null ? request.getLoan().getProductId().toString() : "", "", request.getLoan().getAcctNo(), httpServletRequest);
            log.info("LoanService | updateLoanDraft | Exception: " + e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Please contact the system administrator: " + e.getLocalizedMessage());
        }
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> fetchAllLoanDrafts() {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> existingLoanDraft = loanRepository.findByIsLoanDraftAndRequestStatus(true, RequestStatusEnum.ACTIVE).stream()
                .map(loanDraft -> {
                    LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(loanDraft, false);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View-drafts", loanMap.toString(),
                            "", "", loanResponse.getLoanAccount(), loanDraft.getPrincipal().toString(), loanDraft.getProductName(), "", loanDraft.getAcctNo(), httpServletRequest);

                    return loanResponse;
                }).collect(Collectors.toList());
        if (existingLoanDraft.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "View-drafts", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("No loan draft found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoanDraft);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> filterLoans(UUID loanId, UUID product) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> loanList = loanRepository.findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(product, loanId, RequestStatusEnum.ACTIVE)
                .stream()
                .map(loan -> commonUtil.getLoanResponseBodyDto(loan, false))
                .toList();
        if (loanList.isEmpty()) {

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "Filter loans", "",
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("There are no loans for the productId or loanId provided");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "Filter loans", "",
                "", "", "", "", "", "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanList);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoans(Pageable pageable, Boolean isLoanRecord) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loanBody;
        if (isLoanRecord)
            loanBody = loanRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                    .map(loan -> commonUtil.getLoanResponseBodyDto(loan, false));
        else
            loanBody = loanRequestRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                    .map(loan -> commonUtil.getLoanResponseBodyDto(mapper.convertValue(loan, LoanModel.class), false));

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View all loans", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> findLoanDraftByUserId(UUID userId) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> loans = loanRepository.findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(userId, LoanActivityState.DRAFT, RequestStatusEnum.ACTIVE)
                .stream().map(loan -> commonUtil.getLoanResponseBodyDto(loan, false)).toList();
        if (loans.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("No loan drafts for user: " + userId + " found");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> listAllPendingLoans(Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loans = loanRepository.findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, pageable)
                .map(loan -> commonUtil.getLoanResponseBodyDto(loan, false));

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> filterByLoanStatus(LoanActivityState loanStatus, Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loanBody = loanRepository.findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(loanStatus, RequestStatusEnum.ACTIVE, true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(model, false);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                            "", "", "", "", "", "", "", httpServletRequest);

                    return loanResponse;
                });
        if (loanBody.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);

            throw new NotFoundException("No loan record(s) with status: " + loanStatus + " found");
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanActivityState>> fetchAllLoanStatuses() {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "list-all-pending-loans", loanMap.toString(), null, null, null, "", "", "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), Arrays.asList(LoanActivityState.values()));
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchActiveLoansTiedToAnAccountNumber(String accountNumber, Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());


        UserProfileDto userProfile = getCurrentUserProfile();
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

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", model.getLoanAccount(), model.getPrincipal().toString(), model.getProductName(), model.getCustomerName(), model.getAcctNo(), httpServletRequest);

            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }


    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchLoansTiedToACustomerId(String customerId, Pageable pageable,
                                                                                         LoanFetchType fetchType) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = getCurrentUserProfile();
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

            LoanRepaymentDto loanRepaymentDto = loanOutstandingBalanceCalculator.formulateLoanRepaymentsDto(model);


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

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", model.getLoanAccount(), model.getPrincipal().toString(), model.getProductName(), model.getCustomerNumber(), model.getAccountId(), httpServletRequest);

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
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        if (userProfile != null && userProfile.getBranch_code().size() > 0) {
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
        LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(reroutedLoan, false);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "routing-loans", "",
                "", "", existingLoan.getLoanAccount(), existingLoan.getPrincipal().toString(), existingLoan.getProductName(), existingLoan.getCustomerNumber(), existingLoan.getAcctNo(), httpServletRequest);

        logLoanRoutingActivities(loanId, "Corporate loan booking routed by " + userProfile.getUsername(), userProfile);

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

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    private boolean isBetween(BigDecimal value, BigDecimal minValue, BigDecimal maxValue) {
        return value.compareTo(minValue) >= 0 && value.compareTo(maxValue) <= 0;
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

//    private boolean isLoanTenorWithinProductMinAndMax(LoanDto loan, ProductResponseDto product) {
//
//        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
//        int daysInYear = (int) computeDays.get("year");
//        String interestComputeType = (String) computeDays.get("computeType");
//        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());
//
//        return CommonUtil.isLoanTenorWithinRange(
//                BigDecimal.valueOf(loan.getTenorValue()),
//                loan.getTenorPeriod(),
//                BigDecimal.valueOf(product.getResponseData().getMinLoanTenure()),
//                product.getResponseData().getMinLoanTenurePeriod(),
//                BigDecimal.valueOf(product.getResponseData().getMaxLoanTenure()),
//                product.getResponseData().getMaxLoanTenurePeriod(),
//                isActual360);
//    }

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

    private void sendLoanApprovalNotification(LoanCheckerRequestDto request, LoanRequestModel updatedLoanRequest) {
        // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
        LoanModel loan = new LoanModel();
        BeanUtils.copyProperties(updatedLoanRequest, loan);
        inAppNotificationService.generateInAppNotificationEvent(LoanActivityState.IN_ISSUE.equals(request.getApprovalStatus()) ? NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT : NotificationEventType.LOAN_APPROVAL_EVENT,
                true, loan.getLoanId());
        if (LoanActivityState.APPROVED.equals(loan.getApplicationStage())) {
            emailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction(loan);
        } else if (LoanActivityState.IN_ISSUE.equals(loan.getApplicationStage())) {
            emailNotificationService.sendEmailNotificationOnLoanRejectionAction(updatedLoanRequest);
        }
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
        loanModel.setPrincipal(loanModel.getPrincipal());
        LoanModel createdLoan = loanRepository.save(loanModel);
        generateRepaymentSchedule(createdLoan.getLoanId());

        loanRequest.setLoanId(loanModel.getLoanId());
        loanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
        loanRequest.setLoanMaturityDate(loanModel.getLoanMaturityDate());
    }

    @Async
    protected void generateRepaymentSchedule(UUID loanId) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, false, false, false, false);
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
