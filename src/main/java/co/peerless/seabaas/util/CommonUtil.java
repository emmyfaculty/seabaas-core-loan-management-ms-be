package co.peerless.seabaas.util;

import co.peerless.seabaas.client.account.management.AccountClosureRequestDto;
import co.peerless.seabaas.client.account.management.AccountClosureResponseDto;
import co.peerless.seabaas.client.account.management.AccountManagementClient;
import co.peerless.seabaas.client.account.management.AccountUpdateRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverWireClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.customer.management.CustomerManagementClient;
import co.peerless.seabaas.client.customer.management.CustomerProfileResponseDto;
import co.peerless.seabaas.client.customer.management.CustomerProfileRetrieverService;
import co.peerless.seabaas.client.customer.management.ProfileDto;
import co.peerless.seabaas.client.dms.CollateralDocumentsClient;
import co.peerless.seabaas.client.dms.CollateralResponseWrapper;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveAllUsersByPermissionService;
import co.peerless.seabaas.client.user.RetrieveAllUsersByUserIdsService;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.*;
import co.peerless.seabaas.dto.request.*;
import co.peerless.seabaas.dto.response.*;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.DayCountConvention;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.EmailNotificationStatus;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanFilterRecordStatus;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.enums.OverdraftContractStatus;
import co.peerless.seabaas.enums.PerfomanceConfigurationEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.TranchMethodEnum;
import co.peerless.seabaas.exceptions.*;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.model.lms.ConsumedPortfolioModel;
import co.peerless.seabaas.model.lms.CustomerObligorLimitModel;
import co.peerless.seabaas.model.lms.EmailNotification;
import co.peerless.seabaas.model.lms.LoanActivityModel;
import co.peerless.seabaas.model.lms.LoanAssetModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.model.lms.OverdraftContractModel;
import co.peerless.seabaas.model.lms.PerformanceConfigurationModel;
import co.peerless.seabaas.model.lms.SupportingDocument;
import co.peerless.seabaas.repository.cams.AccountsRepository;
import co.peerless.seabaas.repository.lms.AdditionalFacilityDetailsRepo;
import co.peerless.seabaas.repository.lms.ConsumedPortfolioRepo;
import co.peerless.seabaas.repository.lms.CustomerObligorLimitRepository;
import co.peerless.seabaas.repository.lms.EmailNotificationsRepository;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanAssetRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.repository.lms.OverdraftContractRepository;
import co.peerless.seabaas.repository.lms.PerfomanceConfigurationRepository;
import co.peerless.seabaas.repository.lms.SupportingDocumentRepository;
import co.peerless.seabaas.services.CamsService;
import co.peerless.seabaas.services.ChargeService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;
import io.netty.util.internal.StringUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.ReturnType;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static co.peerless.seabaas.services.LoanService.ACTIVE;
import static co.peerless.seabaas.services.LoanService.APPROVED;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommonUtil {

    public static final int DAYS_IN_WEEK = 7;
    public static final int DAYS_IN_MONTH = 30;
    public static final int MONTHS_IN_QUARTER = 3;

    public static final int QUARTERS_IN_YEAR = 4;

    public static final int HALFS_IN_YEAR = 2;

    public static final int MONTHS_IN_HALF_YEAR = 6;
    public static final int MONTHS_IN_YEAR = 12;

    public static final int DAYS_IN_YEAR = 365;

    public static final int WEEKS_IN_YEAR = 52;
    public static final int HOURS_IN_DAY = 24;
    public static final int WEEKS_IN_MONTH = 4;
    public static final int DAY_VALUE = 1;

    public static final String RANGE= "range";
    public static final String FIXED= "fixed";

    public static final int DECIMAL_RESOLUTION = 10;
    public static final int maxPercent = 100;
    static LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
    private static final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final LoanTranchRepository loanTranchRepository;
    private final CollateralDocumentsClient collateralDocumentsClient;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    private final LoanAssetRepository loanAssetRepository;
    private final CollateralDocumentsClient collateralDocumentClient;
    private final LoanRequestRepository loanRequestRepository;
    private final SupportingDocumentRepository supportingDocumentRepository;
    private final RetrieveAllUsersByPermissionService retrieveAllUsersByPermissionService;
    private final PerfomanceConfigurationRepository performanceConfigurationRepository;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final LoanRepaymentScheduleRepository repaymentScheduleRepository;
    private final LoanRepository loanRepository;
    private final OverdraftContractRepository overdraftContractRepository;
    private final CustomerObligorLimitRepository customerObligorLimitRepository;
    private final AccountRetrieverClient accountRetrieverClient;
    private final AccountRetrieverWireClient accountRetrieverWireClient;
    private final CustomerManagementClient customerManagementClient;
    private final ChargeService chargeService;
    private final EmailNotificationsRepository emailNotificationsRepository;
    private final ConsumedPortfolioRepo consumedPortfolioRepo;
    private final AccountManagementClient accountManagementClient;
    private final RetrieveAllUsersByUserIdsService retrieveAllUsersByUserIdsService;
    private final AccountsRepository accountsRepository;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;


    public static Double formatValueToDecimalPrecision(BigDecimal value, String decimalPattern) {
        DecimalFormat decimalFormat = new DecimalFormat(decimalPattern);
        decimalFormat.setRoundingMode(RoundingMode.HALF_DOWN);
        return Double.parseDouble(decimalFormat.format(value));
    }

    public static boolean containsValidEmail(String emails) {
        return StringUtils.isNotBlank(emails) && StringUtils.contains(emails, "@");
    }

    public void persistEmailNotifications(UUID loanId, UUID requestId, LoanStatus status, List<Personalization> recipientEmails,
                                          NotificationEventType notificationEventType, JSONObject requestData,
                                          ResponseEntity<JsonNode> response, String errors) {
        Collection<EmailNotification> emailNotificationSet = new HashSet<>();
        try {
            boolean isNotificationSentSuccessful = response != null && response.getStatusCode().is2xxSuccessful();
            for (Personalization personalization : recipientEmails) {
                EmailNotification emailNotification = EmailNotification.builder()
                        .recipientEmail(personalization.getAddress())
                        .data(requestData.toString())
                        .errors(errors)
                        .status(isNotificationSentSuccessful ? EmailNotificationStatus.SENT : EmailNotificationStatus.FAILED)
                        .notificationEventType(notificationEventType)
                        .loanStatus(status)
                        .loanId(loanId)
                        .requestId(requestId)
                        .retryCount(0)
                        .lastSentDate(LocalDateTime.now())
                        .createdBy(Constants.SYSTEM_NAME)
                        .dateCreated(LocalDateTime.now())
                        .build();
                emailNotificationSet.add(emailNotification);
            }
            if (!emailNotificationSet.isEmpty()) {
                emailNotificationsRepository.saveAll(emailNotificationSet);
            }
        } catch (Exception exception) {
            log.error("CommonUtil | persistEmailNotifications | Exception occurred while persisting email notification | Exception {}", exception.getLocalizedMessage());
        }
    }


    public static Optional<AccountingEntryDto> findAccountingEntryByEventName(
            List<AccountingEntryDto> accountingEntries, final AccountEventEnum accountEvent) {
        Optional<AccountingEntryDto> accountingEntryDto = accountingEntries.stream()
                .filter(accountingEntry -> accountingEntry.getAccountEvent().name()
                .equalsIgnoreCase(accountEvent.name()))
                .findFirst();
        return accountingEntryDto;
    }

    public static Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> getTaxLedgerCode(
            List<TaxResponseBodyDto.TaxData.TaxImpactedLedger> impactedLedgers) {
        Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> impactedLedger = impactedLedgers.stream()
                .filter(ledger -> !StringUtil.isNullOrEmpty(ledger.getLedger_code()))
                .findFirst();

        if (impactedLedger.isEmpty()) {
            log.info("CommonUtil | getTaxLedgerCode | Tax Ledger array is empty or does not have a valid ledger code");
        }
        return impactedLedger;
    }

    public static void validateCustomerKYC(CustomerProfileResponseDto.CustomerProfileDto customerProfileDto) {
        if (customerProfileDto != null) {
            if (!customerProfileDto.getStatus().equalsIgnoreCase(ACTIVE)
                    && !customerProfileDto.getApprovalStatus().equalsIgnoreCase(APPROVED)) {
                log.info("LoanService | createLoan | Customer's KYC is Incomplete and Account Status is Inactive");
                throw new CustomerKYCException("Customer's KYC is Incomplete and Account Status is Inactive",
                        HttpStatus.BAD_REQUEST);
            } else if (!customerProfileDto.getStatus().equalsIgnoreCase(ACTIVE)) {
                log.info("LoanService | createLoan | Customer's Account Status is Inactive");
                throw new CustomerKYCException("Customer's Account Status is Inactive", HttpStatus.BAD_REQUEST);
            } else if (!customerProfileDto.getApprovalStatus().equalsIgnoreCase(APPROVED)) {
                log.info("LoanService | createLoan | Customer's KYC is Incomplete");
                throw new CustomerKYCException("Customer's KYC is Incomplete", HttpStatus.BAD_REQUEST);
            }
        }
    }

    public static ChargeResponseBodyDto.ResponseData.ChargeImpactedLedger findAccountLedgerByLedgerType(
            List<ChargeResponseBodyDto.ResponseData.ChargeImpactedLedger> impactedLedgers) {
        if (impactedLedgers == null) {
            log.error("CommonUtil| findAccountLedgerByLedgerType | No ledger are configured with this record");
            return null;
        }
        return impactedLedgers.get(0);
    }

    public static ImpactedLedgerDto extractAccountLedger(List<ImpactedLedgerDto> impactedLedgers) {
        if (impactedLedgers == null) {
            log.error("CommonUtil| extractAccountLedger | No ledger are configured with this record");
            return null;
        }
        return impactedLedgers.get(0);
    }

    public static Pageable pageable(int page, int size) {
        Sort sort = Sort.by(Sort.Direction.DESC, "lastModifiedDate", "dateCreated");
        if (page == 0 && size == 0) {
            return PageRequest.of(0, Integer.MAX_VALUE, sort);
        }
        return PageRequest.of(page, size, sort);
    }

    public static Pageable overdraftPageable(int page, int size) {

        Sort sort = Sort.by("dateCreated").descending(); // Sort by DateCreated in descending order
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged(sort);
        } else {
            pageable = PageRequest.of(page, size, sort);
        }
        return pageable;
    }

    public LoanRequestModel updateGateKeeperFields(UserProfileDto userProfile,
                                                   LoanRequestModel loanRequestModel) {
        String branch = "HQ";
        if (!userProfile.getBranch_code().isEmpty()) {
            branch = extractBranchCode(userProfile.getBranch_code().get(0));
        }

        String userFullName = String.format("%s %s",
                userProfile.getFirstname() == null ? "" : userProfile.getFirstname(),
                userProfile.getLastname() == null ? "" : userProfile.getLastname());
        loanRequestModel.setCreatedById(userProfile.getId());
        loanRequestModel.setCreatedBy(userFullName);
        loanRequestModel.setLastModifiedBy(userFullName);
        loanRequestModel.setLastModifiedById(userProfile.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        loanRequestModel.setDateCreated(getCurrentTimestamp());
        loanRequestModel.setTenantId(userProfile.getTenant_id());
        loanRequestModel.setInitiatorBranch(branch == null ? "HQ" : branch);

        return loanRequestModel;
    }

    public static LocalDateTime getNextTrancheDisbursementDate(LoanRepaymentFrequency frequency, int i,
                                                               LocalDate trancheDisbursementDate, Integer trancheTenorValue,
                                                               LoanCustomTenorPeriod customTrancheTenorPeriod) {
        return switch (frequency) {
            case DAILY ->
                java.sql.Date.valueOf(trancheDisbursementDate.plusDays(i)).toLocalDate().atStartOfDay();
            case WEEKLY ->
                java.sql.Date.valueOf(trancheDisbursementDate.plusWeeks(i)).toLocalDate().atStartOfDay();
            case MONTHLY ->
                java.sql.Date.valueOf(trancheDisbursementDate.plusMonths(i)).toLocalDate().atStartOfDay();
            case QUARTERLY ->
                java.sql.Date.valueOf(trancheDisbursementDate.plusMonths(i * 3L)).toLocalDate().atStartOfDay();
            case BI_ANNUALLY ->
                java.sql.Date.valueOf(trancheDisbursementDate.plusMonths(i * 6L)).toLocalDate().atStartOfDay();
            case ANNUALLY ->
                java.sql.Date.valueOf(trancheDisbursementDate.plusYears(i)).toLocalDate().atStartOfDay();
            case CUSTOM ->
                java.sql.Date
                .valueOf(trancheDisbursementDate.plusDays((long) i
                * CommonUtil.convertCustomTenorToDays(customTrancheTenorPeriod) * trancheTenorValue))
                .toLocalDate().atStartOfDay();
        };
    }

    public Collection<LoanTranchModel> approveAndUpdateTranches(LoanRequestModel loanRequest) {
        UserProfileDto userProfile = getCurrentUserProfile();
        Collection<LoanTranchModel> populatedTranchModelList = new ArrayList<>();

        // credit line do not have disbursement, so we skip formulation of tranches
        if (loanRequest.isCreditLine()) {
            return null;
        }
        List<LoanTranchModel> tranchModels = loanTranchRepository.findAllByRequestId(loanRequest.getRequestId());
        if (loanRequest.isTranchedDisbursementEnabled()) {
            if (tranchModels == null || tranchModels.isEmpty()) {
                return null;
            }
            populatedTranchModelList = tranchModels.stream()
                    .map((tranchRequestModel) -> {
                        LocalDateTime scheduledDisbursementDate = loanRequest.getDisburseMethod()
                                .equals(DisbursementMethodEnum.ON_APPROVAL) ? LocalDateTime.now()
                                : tranchRequestModel.getScheduledDisbursementDate();
                        Integer trancheId = tranchRequestModel.getTranchId() != null
                                ? tranchRequestModel.getTranchId()
                                : 1;
                        return formulateTranchModel(
                                loanRequest,
                                loanRequest.getPrincipal().doubleValue(),
                                tranchRequestModel,
                                trancheId,
                                scheduledDisbursementDate
                        );
                    }).collect(Collectors.toList());

        } else {
            LoanTranchModel disbursement = new LoanTranchModel();
            if (loanRequest.getDisburseMethod().equals(DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)) {
                disbursement.setScheduledDisbursementDate(loanRequest.getDisburseDate().toLocalDateTime());
            }
            // Please this is done specifically for restructuring and modification.
            BigDecimal amount = loanRequest.getDisburseAmount() != null
                    ? loanRequest.getDisburseAmount()
                    : loanRequest.getPrincipal();

            disbursement.setPercentage(BigDecimal.valueOf(100));
            disbursement.setDisburseMethod(loanRequest.getDisburseMethod());
            disbursement.setAmount(amount);
            disbursement.setTranchId(1); // default tranchId for normal corporate loan without tranches
            disbursement.setCreatedBy(userProfile.getUsername());
            disbursement.setCreatedById(userProfile.getId());
            disbursement.setDateCreated(LocalDateTime.now());
            disbursement.setDisbursementStatus(DisbursementStatusEnum.PENDING);
            disbursement.setTranchStatus(LoanStatus.APPROVED);
            disbursement.setRequestId(loanRequest.getRequestId());
            populatedTranchModelList.add(disbursement);
        }
        return populatedTranchModelList;
    }

    private static LoanTranchModel formulateTranchModel(LoanRequestModel loanRequest, double disbursementAmount,
            LoanTranchModel loanTranchModel,
            int trancheId, LocalDateTime nextTrancheDisbursementDate) {

        UserProfileDto userProfile = getCurrentUserProfile();
        String userFullname = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        loanTranchModel.setScheduledDisbursementDate(nextTrancheDisbursementDate);
        if ((loanRequest.getStatus().equals(LoanStatus.APPROVED)
                && !TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()))
                || ((TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod())
                && trancheId == 1))) {

            loanTranchModel.setTranchStatus(LoanStatus.APPROVED);
            loanTranchModel.setReviewedBy(userFullname);
            loanTranchModel.setReviewedById(userProfile.getId());
            loanTranchModel.setReviewedDate(getCurrentTimestamp());
            loanTranchModel.setReviewedBranch(userProfile.getBranch());
            loanTranchModel.setReviewerComment(loanRequest.getReviewerComment());
            loanTranchModel.setLastModifiedBy(userFullname);
            loanTranchModel.setLastModifiedById(userProfile.getId());
            loanTranchModel.setLastModifiedDate(getCurrentTimestamp().toLocalDateTime());
        } else {
            loanTranchModel.setTranchStatus(LoanStatus.PENDING_APPROVAL);
        }
        loanTranchModel.setRequestId(loanRequest.getRequestId());
        return loanTranchModel;
    }

    public LoanTermsDto determineLoanTerms(LoanTermsDto request, LoanModel loan,
                                           LoanOutstandingBalanceDto loanOutstandingBalanceDto) {

        boolean isAtLeastOneLoanTermModified = false;

        Integer tenorValue;
        LoanTenorPeriod tenorPeriod;
        BigDecimal principal;
        BigDecimal interestRate;
        LoanRepaymentPattern repaymentPattern;
        // Checking if a loan term was modified
        boolean isTenorValueChanged = !request.getTenorValue()
                .equals(loanOutstandingBalanceDto.getRemainingTenorCountInDays());
        boolean isTenorPeriodChanged = !request.getTenorPeriod().equals(LoanTenorPeriod.DAYS);
        boolean isPrincipalChanged = request.getPrincipal()
                .compareTo(loanOutstandingBalanceDto.getTotalPrincipalOwed()) != 0;
        boolean isInterestRateChanged = request.getInterestRate().compareTo(loan.getInterestRate()) != 0;
        boolean repaymentStartDateChanged = request.getRepaymentStartDate() != null;
        boolean repaymentPatternChanged = !request.getRepaymentPattern().equals(loan.getRepaymentPattern());


        // Determine the updated loan terms
        if (isTenorValueChanged || isTenorPeriodChanged || isPrincipalChanged || isInterestRateChanged
                || repaymentStartDateChanged || repaymentPatternChanged) {
            tenorValue = request.getTenorValue();
            tenorPeriod = request.getTenorPeriod();
            principal = request.getPrincipal();
            interestRate = request.getInterestRate();
            repaymentPattern = request.getRepaymentPattern();
            isAtLeastOneLoanTermModified = true;
        } else {
            tenorValue = loan.getTenorValue();
            tenorPeriod = loan.getTenorPeriod();
            principal = loan.getPrincipal();
            repaymentPattern = request.getRepaymentPattern();
            interestRate = loan.getInterestRate();
            repaymentPattern = request.getRepaymentPattern();

        }

        return new LoanTermsDto(tenorValue, tenorPeriod, principal, interestRate, isAtLeastOneLoanTermModified,
                request.getRepaymentStartDate(), repaymentPattern);
    }

    public static UserProfileDto getCurrentUserProfile() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null) {
            return (UserProfileDto) authentication.getPrincipal();
        }
        // Fallback for scheduled jobs where the SecurityContext is not populated
        UserProfileDto systemProfile = TokenContextHolder.getSystemProfile();
        if (systemProfile != null) {
            return systemProfile;
        }
        throw new IllegalStateException("No authentication context available — SecurityContext has no authentication and no system profile is set in TokenContextHolder");
    }

    public static UserProfileDto getUserDetails(RetrieveUserDetailsService retrieveUserDetailsService, String token) {
        DecodeDto decode = new DecodeDto();
        decode.setToken(token);

        return (UserProfileDto) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    public static void setSecurityContextDetails(RetrieveUserDetailsService retrieveUserDetailsService, String token) {

        DecodeDto decode = new DecodeDto();
        decode.setToken(token);

        UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decode, token);

        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                userProfile,
                token,
                userProfile.getUser_permissions()
                        .stream().map(SimpleGrantedAuthority::new).collect(Collectors.toList()));

        authenticationToken.setDetails(
                new WebAuthenticationDetailsSource().buildDetails(getCurrentHttpServletRequest()));

        SecurityContextHolder.getContext().setAuthentication(authenticationToken);

    }

    public static String getCurrentUserToken() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null) {
            return authentication.getCredentials().toString();
        }
        // Fallback for scheduled jobs (e.g. LoanDisbursementJob) where there is no HTTP request context
        // and the SecurityContext may not be populated when a cached system token is reused.
        String systemToken = TokenContextHolder.getSystemToken();
        if (systemToken != null) {
            return systemToken;
        }
        throw new IllegalStateException("No authentication context available — SecurityContext has no authentication and no system token is set in TokenContextHolder");
    }

    public static HttpServletRequest getCurrentHttpServletRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

        if (attributes != null) {
            return HttpRequestCloner.cloneRequest(attributes.getRequest());
        }
        return null;

    }

    public static String extractBranchCode(String jsonString) {
        String branchCode = "HQ";
        try {
            JsonElement jsonElement = new Gson().fromJson(jsonString, JsonElement.class);

            if (jsonElement.isJsonObject()) {
                JsonObject jsonObject = jsonElement.getAsJsonObject();
                if (jsonObject.has("code")) {
                    branchCode = jsonObject.get("code").getAsString();
                } else {
                    log.error("CommonUtil | extractBranchCode | JSON object does not contain 'code' field");
                }
            } else if (jsonElement.isJsonPrimitive()) {
                JsonPrimitive jsonPrimitive = jsonElement.getAsJsonPrimitive();
                if (jsonPrimitive.isString()) {
                    branchCode = jsonPrimitive.getAsString();
                } else {
                    log.error("CommonUtil | extractBranchCode | JSON primitive is not a string");
                }
            } else {
                log.error("CommonUtil | extractBranchCode | JSON element is not an object or primitive");
            }
        } catch (JsonSyntaxException e) {
            log.error("CommonUtil | extractBranchCode | JSON syntax error: " + e.getMessage());
        } catch (Exception e) {
            log.error("CommonUtil | extractBranchCode | Exception: " + e.getMessage());
        }
        return branchCode;
    }

    public static String extractBranchName(String jsonString) {
        String branchName = "HQ";
        try {
            JsonElement jsonElement = new Gson().fromJson(jsonString, JsonElement.class);

            if (jsonElement.isJsonObject()) {
                JsonObject jsonObject = jsonElement.getAsJsonObject();
                if (jsonObject.has("name")) {
                    branchName = jsonObject.get("name").getAsString();
                } else {
                    log.error("CommonUtil | extractBranchName | JSON object does not contain 'name' field");
                }
            } else if (jsonElement.isJsonPrimitive()) {
                JsonPrimitive jsonPrimitive = jsonElement.getAsJsonPrimitive();
                if (jsonPrimitive.isString()) {
                    branchName = jsonPrimitive.getAsString();
                } else {
                    log.error("CommonUtil | extractBranchName | JSON primitive is not a string");
                }
            } else {
                log.error("CommonUtil | extractBranchName | JSON element is not an object or primitive");
            }
        } catch (JsonSyntaxException e) {
            log.error("CommonUtil | extractBranchName | JSON syntax error: " + e.getMessage());
        } catch (Exception e) {
            log.error("CommonUtil | extractBranchName | Exception: " + e.getMessage());
        }
        return branchName;
    }

    public BigDecimal getSumOfLoanContractsByCreditLine(final UUID creditLineId) {

        List<LoanModel> loanContracts = loanRepository.findAllByCreditLineId(creditLineId);

        BigDecimal sumOfContracts = BigDecimal.ZERO;
        for (LoanModel loanContract : loanContracts) {
            try {
                String accessToken = CommonUtil.getCurrentUserToken();
                ResponseEntity<AccountRetrieverResponseDto> accountdetails
                        = accountRetrieverClient.fetchAccountDetails(loanContract.getLoanAccount(), CommonUtil.prependBearerToAccessToken(accessToken));

                if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null
                        || accountdetails.getBody().getValue().getAvailableBalance() == null) {
                    log.error("Exception occurred while processing the account balance for loan account [{}] . Account response is missing account balance attribute", loanContract.getLoanAccount());

                }
                sumOfContracts.add(accountdetails.getBody().getValue().getAvailableBalance());
            } catch (Exception e) {
                log.error("CorporateLoanService | createLoanRequest | Exception Querying Loan Account: {}", e.getLocalizedMessage());
            }
        }
        return sumOfContracts;
    }

    public static boolean hasAnyDueDisbursement(LoanRequestModel loanRequest, LocalDate cobDate) {
//        log.info("hasAnyDueDisbursement {}" + loanRequest);
        return (loanRequest.getTranches().stream()
                .anyMatch(disbursement -> (disbursement != null && disbursement.getScheduledDisbursementDate() != null
                && (disbursement.getScheduledDisbursementDate().toLocalDate().isBefore(cobDate)
                || disbursement.getScheduledDisbursementDate().toLocalDate().isEqual(cobDate))
                && disbursement.getDisbursementStatus().equals(DisbursementStatusEnum.PENDING))));
    }

    public static boolean isCorporateLoan(LoanTypesEnum loanType) {
        return loanType != null && loanType.equals(LoanTypesEnum.CORPORATE);
    }

    public static boolean isOverdraftLoan(LoanTypesEnum loanType) {
        return loanType != null && loanType.equals(LoanTypesEnum.OVERDRAFT);
    }

    public LoanResponseBodyDto getLoanResponseBodyDto(LoanModel existingLoan, boolean fetchLoanContractBalance) {
        loanResponse = new LoanResponseBodyDto();
        loanResponse.setLoan(convertModelToDto(existingLoan));
        loanResponse.setLoanAccount(existingLoan.getLoanAccount());
        loanResponse.setLoanId(existingLoan.getLoanId());
        loanResponse.setLoanStatus(existingLoan.getApplicationStage());
        loanResponse.setDisburseAmount(existingLoan.getDisburseAmount());
        loanResponse.setIsMoratoriumReq(existingLoan.getIsMoratoriumReq());
        loanResponse.setMoratoriumType(existingLoan.getMoratoriumType());
        loanResponse.setMoratoriumValue(existingLoan.getMoratoriumValue());
        loanResponse.setMoratoriumPeriod(existingLoan.getMoratoriumPeriod());
        loanResponse.setMoratoriumDuration(existingLoan.getMoratoriumDuration());
        loanResponse.setProductName(existingLoan.getProductName());
        loanResponse.setUpdatedOn(existingLoan.getLastModifiedDate());
        loanResponse.setReviewedBy(existingLoan.getReviewedBy());
        loanResponse.setLoanTypeId(existingLoan.getLoanTypeId());
        loanResponse.setBookedDate(existingLoan.getBookingDate());
        loanResponse.setLoanTypeName(existingLoan.getLoanTypeName());
        loanResponse.setInitiatedBy(existingLoan.getCreatedBy());
        loanResponse.setIsDraft(existingLoan.getIsLoanDraft());
        loanResponse.setIsRecord(existingLoan.getIsLoanRecord());
        loanResponse.setIsRequest(existingLoan.getIsLoanRequest());
        loanResponse.setRecordStatus(existingLoan.getRequestStatus());
        loanResponse.setUpdatedColumns(existingLoan.getChangedColumns());
        loanResponse.setLoanMaturityDate(existingLoan.getLoanMaturityDate());
        loanResponse.setCreatedOn(existingLoan.getDateCreated());
        loanResponse.setDisbursedDate(existingLoan.getDisburseDate());
        loanResponse.setLoanRequestType(existingLoan.getLoanRequestType());
        loanResponse.setCharges(chargeService.getAllChargesByLoanIdOrRequestId(existingLoan.getLoanId()));
        loanResponse.setDisbursementTranches(formulateDisbursementTrancheResponse(existingLoan.getLoanId(), Boolean.FALSE));

        BigDecimal sumOfLoanContracts = BigDecimal.ZERO;
        if (existingLoan.isCreditLine()) {
            if (fetchLoanContractBalance) {
                sumOfLoanContracts = getSumOfLoanContractsByCreditLine(existingLoan.getLoanId());
            }
            loanResponse.setLoanContracts(getLoanContractResponseBodyWrapperDto(existingLoan.getLoanId(), existingLoan.getPrincipal(), sumOfLoanContracts));
        }

        try {

            String token = getCurrentUserToken();

            loanRequestRepository.findByLoanId(existingLoan.getLoanId())
                    .stream()
                    .findFirst()
                    .ifPresent(loanRequest -> {
                        List<LoanAssetModel> loanAssetModelList = loanAssetRepository
                                .findAllByRequestId(loanRequest.getRequestId())
                                .stream()
                                .peek(loanAsset -> {
                                    if (!loanAsset.getIsCashCollateral()) {
                                        String fileUrl = retrieveDocumentUrl(loanAsset.getDocumentReferenceId(),
                                                token, collateralDocumentClient);
                                        loanAsset.setFileUrl(fileUrl);
                                    }
                                })
                                .collect(Collectors.toList());

                        loanResponse.setCollaterals(loanAssetModelList);
                    });
        } catch (Exception e) {
            log.error("CommonUtil | getLoanResponseBodyDto | Collateral | Exception: {}", e.getLocalizedMessage());
        }

        try {
            if(existingLoan.getIsLoanDraft() != null){
                Optional<AdditionalFacilityDetailsModel> additionalFacilityOpt = additionalFacilityDetailsRepo.findByLoanIdOpt(existingLoan.getLoanId());
                if(additionalFacilityOpt.isPresent()){
                    AdditionalFacilityDetailsModel additionalFacility = additionalFacilityOpt.get();
                    log.info("Additional Details found. Facility ID: {}", additionalFacility.getFacilityId());
                    loanResponse.setAdditionalFacilityDetails(additionalFacility);
                }else{
                    log.warn("No Additional Facility Details found for Loan ID: {}", existingLoan.getLoanId());
                }

            }else {
                log.warn("Loan Id is null");
            }

        } catch (Exception e) {
            log.error("CommonUtil | getLoanResponseBodyDto | additionalFacilityDetailsRepo | Exception: {}", e.getLocalizedMessage());
        }
        return loanResponse;
    }

    public LoanContractResponseBodyWrapperDto getLoanContractResponseBodyWrapperDto(UUID loanId, BigDecimal principal, BigDecimal sumOfApprovedLoanContracts) {

        try {
            List<LoanModel> loanContracts = loanRepository.findAllByCreditLineId(loanId);
            List<LoanRequestModel> loanRequestContracts = loanRequestRepository.findAllByCreditLineIdAndLoanRequestTypeAndLoanIdIsNull(loanId, LoanRequestType.BOOKING);

            List<LoanContractResponseBodyDto> loanContractResponseBodyWrapperDtoList = Stream.concat(
                    loanContracts.stream()
                            .map(loanContractModel -> {
                                LoanContractResponseBodyDto loanContractResponseBody = new LoanContractResponseBodyDto();
                                BeanUtils.copyProperties(loanContractModel, loanContractResponseBody);
                                return loanContractResponseBody;
                            }),
                    loanRequestContracts.stream()
                            .map(loanRequestModel -> {
                                LoanContractResponseBodyDto loanContractResponseBody = new LoanContractResponseBodyDto();
                                BeanUtils.copyProperties(loanRequestModel, loanContractResponseBody);
                                return loanContractResponseBody;
                            })).collect(Collectors.toList());

            LoanContractResponseBodyWrapperDto loanContractResponseBodyWrapper = new LoanContractResponseBodyWrapperDto();
            loanContractResponseBodyWrapper.setLoanContracts(loanContractResponseBodyWrapperDtoList);
            loanContractResponseBodyWrapper.setGlobalLimit(principal);
            loanContractResponseBodyWrapper.setOutstandingBalance(principal.subtract(sumOfApprovedLoanContracts));
            loanContractResponseBodyWrapper.setTotalApprovedAmount(sumOfApprovedLoanContracts);
            return loanContractResponseBodyWrapper;
        } catch (Exception exception) {
            log.error("CommonUtil | getLoanContractResponseBodyWrapperDto | Exception: {}", exception.getLocalizedMessage());
            return null;
        }
    }

    public LoanResponseBodyDto getLoanResponseBodyDto(LoanRequestModel existingLoanRequest, boolean skipCollateraObjects) {
        String token = getCurrentUserToken();

        loanResponse = new LoanResponseBodyDto();
        loanResponse.setLoan(convertModelToDto(existingLoanRequest));
        loanResponse.setLoanAccount(existingLoanRequest.getLoanAccount());
        loanResponse.setRequestId(existingLoanRequest.getRequestId());
        loanResponse.setDisburseAmount(existingLoanRequest.getDisburseAmount());
        loanResponse.setLoanId(existingLoanRequest.getLoanId());
        loanResponse.setIsMoratoriumReq(existingLoanRequest.getIsMoratoriumReq());
        loanResponse.setMoratoriumType(existingLoanRequest.getMoratoriumType());
        loanResponse.setMoratoriumValue(existingLoanRequest.getMoratoriumValue());
        loanResponse.setMoratoriumPeriod(existingLoanRequest.getMoratoriumPeriod());
        loanResponse.setMoratoriumDuration(existingLoanRequest.getMoratoriumDuration());
        loanResponse.setLoanStatus(existingLoanRequest.getApplicationStage());
        loanResponse.setProductName(existingLoanRequest.getProductName());
        loanResponse.setUpdatedOn(existingLoanRequest.getLastModifiedDate());
        loanResponse.setReviewedBy(existingLoanRequest.getReviewedBy());
        loanResponse.setLoanTypeId(existingLoanRequest.getLoanTypeId());
        loanResponse.setLoanTypeName(existingLoanRequest.getLoanTypeName());
        loanResponse.setInitiatedBy(existingLoanRequest.getCreatedBy());
        loanResponse.setIsDraft(existingLoanRequest.getIsLoanDraft());
        loanResponse.setIsRecord(existingLoanRequest.getIsLoanRecord());
        loanResponse.setIsRequest(existingLoanRequest.getIsLoanRequest());
        loanResponse.setDisbursementTranches(
                formulateDisbursementTrancheResponse(existingLoanRequest.getRequestId(), Boolean.TRUE));
        loanResponse.setRecordStatus(existingLoanRequest.getRequestStatus());
        loanResponse.setUpdatedColumns(existingLoanRequest.getChangedColumns());
        loanResponse.setLoanRequestType(existingLoanRequest.getLoanRequestType());
        loanResponse.setCreatedOn(existingLoanRequest.getDateCreated());
        loanResponse.setReviewedOn(existingLoanRequest.getReviewedDate());
        loanResponse.setBookedDate(existingLoanRequest.getDateCreated());
        loanResponse.setBookedDate(existingLoanRequest.getDateCreated());
        loanResponse.setSupportingDocuments(retrieveUploadedSupportingDoc(existingLoanRequest, token));
        loanResponse.setCharges(chargeService.getAllChargesByLoanIdOrRequestId(existingLoanRequest.getRequestId()));

        if (LoanStatus.APPROVED.equals(existingLoanRequest.getStatus()) && existingLoanRequest.getLoanId() != null) {
            loanResponse.setLoanContracts(getLoanContractResponseBodyWrapperDto(existingLoanRequest.getLoanId(), existingLoanRequest.getPrincipal(), getSumOfLoanContractsByCreditLine(existingLoanRequest.getLoanId())));
        }

        try {

            if (!skipCollateraObjects) {
                // Retrieve the loan asset list by request ID
                List<LoanAssetModel> loanAssetList = loanAssetRepository
                        .findAllByRequestId(existingLoanRequest.getRequestId());

                // If the loan ID is not null, retrieve existing assets and handle modifications
                if (existingLoanRequest.getLoanId() != null) {
                    List<LoanAssetModel> exisitingAssetList = loanAssetRepository
                            .findAllByLoanIdAndIsRequestFalse(existingLoanRequest.getLoanId());

                    // Process each existing asset and add modified assets to the loan asset list
                    for (LoanAssetModel loanAsset : exisitingAssetList) {
                        if (loanAsset.getModificationRequestData() != null) {
                            LoanAssetModel modifiedAsset = mapper.readValue(loanAsset.getModificationRequestData(),
                                    LoanAssetModel.class);
                            loanAssetList.add(modifiedAsset);
                        }
                    }

                }
                loanAssetList.forEach(loanAsset -> {
                    if (!loanAsset.getIsCashCollateral()) {
                        // Call getUrl endpoint
                        String fileUrl = retrieveDocumentUrl(loanAsset.getDocumentReferenceId(), token,
                                collateralDocumentsClient);
                        loanAsset.setFileUrl(fileUrl);
                    }
                });

                loanResponse.setCollaterals(loanAssetList);
            }
        } catch (Exception e) {
            log.error("CommonUtil | getLoanResponseBodyDto | Exception: {}", e.getLocalizedMessage());
        }

        try {
            Optional.ofNullable(additionalFacilityDetailsRepo.findByRequestId(existingLoanRequest.getRequestId()))
                    .ifPresent(list -> list.forEach(
                    additionalDetails -> loanResponse.setAdditionalFacilityDetails(additionalDetails)));
        } catch (Exception e) {
            log.error("CommonUtil | getLoanResponseBodyDto | additionalFacilityDetailsRepo | Exception: {}",
                    e.getLocalizedMessage());
        }

        return loanResponse;
    }

    public static String retrieveDocumentUrl(UUID documentReferenceId, String token,
            CollateralDocumentsClient collateralDocumentsClient) {
        if (documentReferenceId != null) {
            ResponseEntity<CollateralResponseWrapper> collateralDetails = collateralDocumentsClient
                    .fetchCollaterals(documentReferenceId, token);

            if (collateralDetails.getStatusCode().is2xxSuccessful()) {
                return Objects.requireNonNull(collateralDetails.getBody()).getData() != null
                        ? collateralDetails.getBody().getData().getUrl()
                        : null;
            } else if (collateralDetails.getStatusCode().is4xxClientError()) {
                return null;
            } else {
                log.error("Oops! An error occurred while processing your request. Kindly contact systems administrator");
                return null;
            }
        }
        return null;
    }

    private List<SupportingDocumentDto> retrieveUploadedSupportingDoc(LoanRequestModel loanRequestModel, String token) {

        List<SupportingDocumentDto> supportingDocumentDtos = new ArrayList<>();
        List<SupportingDocument> supportingDocumentDtoList = supportingDocumentRepository
                .findByRequestId(loanRequestModel.getRequestId());

        supportingDocumentDtoList.forEach(supportingDocument -> {
            // Call getUrl endpoint
            String url = retrieveDocumentUrl(supportingDocument.getDocumentReferenceId(), token,
                    collateralDocumentsClient);
            SupportingDocumentDto supportingDocumentDto = new SupportingDocumentDto();
            supportingDocumentDto.setUrl(url);
            supportingDocumentDto.setDocumentReferenceId(supportingDocument.getDocumentReferenceId());
            supportingDocumentDto.setFileName(supportingDocument.getFileName());
            supportingDocumentDtos.add(supportingDocumentDto);
        });

        return supportingDocumentDtos;
    }

    public DisbursementTrancheResponseDto formulateDisbursementTrancheResponse(UUID loanId, Boolean isRequest) {
        List<DisbursementTrancheResponseDto.DisbursementTranch> disbursementTranches = new ArrayList<>();
        BigDecimal totalTranchAllocations = new BigDecimal("0.00");
        BigDecimal loanPrincipal = null;
        List<LoanRequestModel> loanRequestModels = null;

        if (loanId != null) {
            List<LoanTranchModel> loanTranchRequestModelList = null;
            if (isRequest) {
                loanTranchRequestModelList = loanTranchRepository.findAllByRequestId(loanId);
                loanRequestModels = loanRequestRepository.findByRequestIdAndLoanRequestTypeIn(loanId,
                        Arrays.asList(LoanRequestType.BOOKING));
                if (loanRequestModels != null && loanRequestModels.size() > 0) {
                    loanPrincipal = loanRequestModels.get(0).getPrincipal();
                }
            } else {
                loanTranchRequestModelList = loanTranchRepository.findAllByLoanId(loanId);
                loanRequestModels = loanRequestRepository.findByLoanIdAndLoanRequestTypeIn(loanId,
                        Arrays.asList(LoanRequestType.BOOKING));
                if (loanRequestModels != null && loanRequestModels.size() > 0) {
                    loanPrincipal = loanRequestModels.get(0).getPrincipal();
                }
            }
            if (loanTranchRequestModelList != null) {
                for (LoanTranchModel loanTranchRequestModel : loanTranchRequestModelList) {
                    DisbursementTrancheResponseDto.DisbursementTranch trancheResponseDto = new DisbursementTrancheResponseDto.DisbursementTranch();
                    BeanUtils.copyProperties(loanTranchRequestModel, trancheResponseDto);
                    disbursementTranches.add(trancheResponseDto);
                    totalTranchAllocations = totalTranchAllocations.add(loanTranchRequestModel.getAmount());
                }
            }
        }

        DisbursementTrancheResponseDto disbursementTrancheResponse = new DisbursementTrancheResponseDto();
        disbursementTrancheResponse.setTotalTranchAllocations(totalTranchAllocations);
        disbursementTrancheResponse.setOutstandingUnallocatedAmt(
                loanPrincipal == null ? null : loanPrincipal.subtract(totalTranchAllocations));
        disbursementTrancheResponse.setTranches(disbursementTranches);
        return disbursementTrancheResponse;
    }

    public static String getUsername(UserProfileDto userProfile) {
        return userProfile.getUsername() != null ? userProfile.getUsername()
                : (userProfile.getFirstname() + userProfile.getLastname());
    }

    public static String retrieveToken(String authorizationHeader) {
        String token = "token";

        String[] tokens = authorizationHeader.split(" ");
        if (tokens.length > 1) {
            token = tokens[1];
        }

        return token;
    }

    public BigDecimal getPrincipalBalance(String loanAccount) {
        try {
            ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverWireClient
                    .fetchAccountDetails(loanAccount,
                            CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));

            return Optional.ofNullable(accountDetails.getBody())
                    .map(body -> {
                        if (body.getValue() == null || body.getValue().getAvailableBalance() == null) {
                            throw new AccountOperationException(body.getErrorMessage(),
                                    HttpStatus.UNPROCESSABLE_ENTITY);
                        }
                        return body.getValue().getAvailableBalance();
                    })
                    .orElseThrow(() -> new AccountOperationException("Unable to fetch principal balance",
                    HttpStatus.UNPROCESSABLE_ENTITY));
        } catch (HttpClientErrorException e) {
            throw new AccountOperationException("Client error when fetching account details: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        } catch (HttpServerErrorException e) {
            throw new AccountOperationException("Server error when fetching account details: " + e.getMessage(),
                    HttpStatus.EXPECTATION_FAILED);
        } catch (ResourceAccessException e) {
            throw new AccountOperationException("Network error when fetching account details: " + e.getMessage(),
                    HttpStatus.SERVICE_UNAVAILABLE);
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    public static LoanResponseDto fromEntity(LoanRequestModel loanRequestModel) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        LoanResponseDto loanResponseDto = new LoanResponseDto();
        modelMapper.map(loanRequestModel, loanResponseDto);
        loanResponseDto.setEmails(emailStringToListDeserializer(loanRequestModel.getEmails()));
        loanResponseDto.setProductCategoryName(loanRequestModel.getProductCategoryName());
        loanResponseDto.setProductTypeName(loanRequestModel.getProductTypeName());
        LocalDate startDate = loanRequestModel.getRepaymentStartDate();
        if (startDate != null) {
            Timestamp ts = Timestamp.valueOf(startDate.atStartOfDay());
            loanResponseDto.setCustomStartDate(ts);
        } else {
            loanResponseDto.setCustomStartDate(null);
        }
        loanResponseDto.setCustomTenorDuration(loanRequestModel.getCustomTenorDuration());
        loanResponseDto.setCustomTenor(loanRequestModel.getCustomTenor());
        return loanResponseDto;
    }


    public static LoanResponseDto convertModelToDto(LoanRequestModel loanRequestModel) {
        return fromEntity(loanRequestModel);
    }

    public static LoanResponseDto fromEntity(LoanModel loanModel) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        LoanResponseDto loanResponseDto = new LoanResponseDto();
        modelMapper.map(loanModel, loanResponseDto);
        loanResponseDto.setEmails(emailStringToListDeserializer(loanModel.getEmails()));
        loanResponseDto.setProductCategoryName(loanModel.getProductCategoryName());
        loanResponseDto.setProductTypeName(loanModel.getProductTypeName());
        loanResponse.setBookedDate(loanModel.getBookingDate());
        LocalDate startDate = loanModel.getRepaymentStartDate();
        if (startDate != null) {
            Timestamp ts = Timestamp.valueOf(startDate.atStartOfDay());
            loanResponseDto.setCustomStartDate(ts);
        } else {
            loanResponseDto.setCustomStartDate(null);
        }
        loanResponseDto.setCustomTenorDuration(loanModel.getCustomTenorDuration());
        loanResponseDto.setCustomTenor(loanModel.getCustomTenor());
        return loanResponseDto;
    }

    public static BigDecimal roundBigDecimalAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static LoanResponseDto convertModelToDto(LoanModel loanModel) {
        return fromEntity(loanModel);
    }

    private static String maskBVN(String bvn) {
        if (bvn == null || bvn.length() < 6) {
            return bvn;
        }
        int length = bvn.length();
        return bvn.substring(0, length - 6) + "******";
    }

    public static List<String> emailStringToListDeserializer(String emailsString) {
        if ((emailsString != null && !emailsString.isEmpty()) && (emailsString.contains("[") && emailsString.contains("]"))) {
            try {
                emailsString = emailsString.trim();
                return Stream.of(emailsString.substring(1, emailsString.length() - 1).split(",\\s*"))
                        .map(email -> email.replaceAll("[\"\\[\\]]", "").trim()) // Remove quotes and trim whitespace
                        .filter(email -> !email.isEmpty()) // Filter out empty entries
                        .collect(Collectors.toList());
            } catch (Exception exception) {
                log.error("CommonUtil | emailStringToListDeserializer | Exception occurred deserializing email string: Exception {}", exception.getLocalizedMessage());
            }
        }
        return List.of();
    }

    public static BigDecimal getTotalNumberOfDays(Integer value, LoanTenorPeriod duration) {
        Duration durationObj;
        switch (duration) {
            case HOURS:
                durationObj = Duration.ofHours(value.longValue());
                break;
            case DAYS:
                return BigDecimal.valueOf(value.longValue());
            case WEEKS:
                durationObj = Duration.ofDays(value.longValue());
                break;
            case MONTHS:
                durationObj = Duration.ofDays(value.longValue() * 30);
                break;
            case YEARS:
                durationObj = Duration.ofDays(value.longValue() * 365);
                break;
            default:
                throw new BadRequestException("Invalid duration: " + duration);
        }

        return BigDecimal.valueOf(durationObj.toDays());
    }

    public static  String generateUniqueLoanAccountNumber(LoanRequestModel existingLoanRequest,
            LoanRequestRepository loanRepository) {
        while (true) {
            String loanAccountNumber = LoanAccountNumberGenerator
                    .generateLoanAccountNumber(existingLoanRequest.getDateCreated(),
                            existingLoanRequest.getCustomerId(),
                            existingLoanRequest.getPrincipal(),
                            existingLoanRequest.getCurrency(),
                            existingLoanRequest.getProductId(), existingLoanRequest.getRequestId());

            loanAccountNumber = String.format("%s%s", "LM", loanAccountNumber);

            Optional<LoanRequestModel> loanModelOptional = loanRepository.findByLoanAccount(loanAccountNumber);
            if (loanModelOptional.isEmpty()) {
                return loanAccountNumber; // Unique loan account number found
            }
            // If loan account number already exists, generate a new one and loop again
        }
    }

    /**
     * Overloaded method to generate unique loan account number for bulk loan requests
     */
    public String generateUniqueLoanAccountNumber(BulkLoanRequestModel bulkLoanRequest,
            LoanRepository loanRepository) {
        while (true) {
            String loanAccountNumber = LoanAccountNumberGenerator
                    .generateLoanAccountNumber(bulkLoanRequest.getDateCreated(),
                            bulkLoanRequest.getCustomerId(),
                            bulkLoanRequest.getPrincipal(),
                            bulkLoanRequest.getCurrency(),
                            bulkLoanRequest.getProductId(), bulkLoanRequest.getRequestId());

            loanAccountNumber = String.format("%s%s", "LM", loanAccountNumber);

            Optional<LoanModel> loanModelOptional = loanRepository.findByLoanAccount(loanAccountNumber);
            if (loanModelOptional.isEmpty()) {
                return loanAccountNumber; // Unique loan account number found
            }
            // If loan account number already exists, generate a new one and loop again
        }
    }

    public AccountOpeningRequestDto formulateAccountOpeningRequest(LoanRequestModel loanModel,
            PropConfigs propConfigs) {

        String branchCode = loanModel.getCustomerBranch();
        log.info("Branch code of customer account now being used as branchCode: {}", branchCode);

        AccountOpeningRequestDto accountOpeningRequestDto = new AccountOpeningRequestDto();
        accountOpeningRequestDto.setAccountNo(loanModel.getLoanAccount());
        accountOpeningRequestDto.setCustomerId(loanModel.getCustomerId());
        accountOpeningRequestDto
                .setAccountName(String.format("%s - %s", loanModel.getCustomerName(), loanModel.getLoanAccount()));
        accountOpeningRequestDto.setAccountDescription("LOAN ACCOUNT");
        accountOpeningRequestDto.setAccountType(propConfigs.getAccountType());
        accountOpeningRequestDto.setBranchCode(branchCode);
        accountOpeningRequestDto.setCurrencyCode(loanModel.getCurrency());
        accountOpeningRequestDto.setPostedBy(loanModel.getReviewedBy());
        accountOpeningRequestDto.setCreditBalanceUpdateFrequency(propConfigs.getCreditBalUpdateFreq());
        accountOpeningRequestDto.setDebitBalanceUpdateFrequency(propConfigs.getDebitBalUpdateFreq());
        accountOpeningRequestDto.setCreatedBy(loanModel.getCreatedBy());
        accountOpeningRequestDto.setApprovedBy(loanModel.getReviewedBy());
        accountOpeningRequestDto.setBranchCodeOfInitiator(loanModel.getInitiatorBranch());
        accountOpeningRequestDto.setBranchCodeOfApprover(loanModel.getReviewerBranch());
        accountOpeningRequestDto.setDateApproved(convertDateString(new Date().toString()));
        accountOpeningRequestDto.setMinBalance(BigDecimal.valueOf(Long.parseLong(propConfigs.getMinBalance())));
        accountOpeningRequestDto.setMaxBalance(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto.setMaxDailyCredit(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto.setMaxOneTimeDebit(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto
                .setMaxDailyDebit(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto.setTenantId(loanModel.getTenantId());
        accountOpeningRequestDto.setFreezeCode(propConfigs.getFreezeCode());
        accountOpeningRequestDto
                .setAccountCategory(BigDecimal.valueOf(Long.parseLong(propConfigs.getAccountCategory())));
        accountOpeningRequestDto.setPrimaryRelationshipManager(loanModel.getRelationshipOfficerCode());

        populateAccountParentAndSubLedgerIds(loanModel, accountOpeningRequestDto);

        return accountOpeningRequestDto;
    }

    /**
     * Overloaded method for LoanModel (used in bulk loan processing)
     * Formulates account opening request DTO from loan model details
     * 
     * @param loanModel The loan model (not loan request)
     * @param propConfigs Property configurations
     * @return AccountOpeningRequestDto with all required fields populated
     */
    public AccountOpeningRequestDto formulateAccountOpeningRequest(LoanModel loanModel,
            PropConfigs propConfigs) {

        String branchCode = loanModel.getCustomerBranch();
        log.info("Branch code of customer account now being used as branchCode: {}", branchCode);

        AccountOpeningRequestDto accountOpeningRequestDto = new AccountOpeningRequestDto();
        accountOpeningRequestDto.setAccountNo(loanModel.getLoanAccount());
        accountOpeningRequestDto.setCustomerId(loanModel.getCustomerId());
        accountOpeningRequestDto
                .setAccountName(String.format("%s - %s", loanModel.getCustomerName(), loanModel.getLoanAccount()));
        accountOpeningRequestDto.setAccountDescription("LOAN ACCOUNT");
        accountOpeningRequestDto.setAccountType(propConfigs.getAccountType());
        accountOpeningRequestDto.setBranchCode(branchCode);
        accountOpeningRequestDto.setCurrencyCode(loanModel.getCurrency());
        accountOpeningRequestDto.setPostedBy(loanModel.getReviewedBy());
        accountOpeningRequestDto.setCreditBalanceUpdateFrequency(propConfigs.getCreditBalUpdateFreq());
        accountOpeningRequestDto.setDebitBalanceUpdateFrequency(propConfigs.getDebitBalUpdateFreq());
        accountOpeningRequestDto.setCreatedBy(loanModel.getCreatedBy());
        accountOpeningRequestDto.setApprovedBy(loanModel.getReviewedBy());
        accountOpeningRequestDto.setBranchCodeOfInitiator(loanModel.getInitiatorBranch());
        accountOpeningRequestDto.setBranchCodeOfApprover(loanModel.getReviewerBranch());
        accountOpeningRequestDto.setDateApproved(convertDateString(new Date().toString()));
        accountOpeningRequestDto.setMinBalance(BigDecimal.valueOf(Long.parseLong(propConfigs.getMinBalance())));
        accountOpeningRequestDto.setMaxBalance(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto.setMaxDailyCredit(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto.setMaxOneTimeDebit(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto
                .setMaxDailyDebit(BigDecimal.ZERO.subtract(BigDecimal.ONE));
        accountOpeningRequestDto.setTenantId(loanModel.getTenantId());
        accountOpeningRequestDto.setFreezeCode(propConfigs.getFreezeCode());
        accountOpeningRequestDto
                .setAccountCategory(BigDecimal.valueOf(Long.parseLong(propConfigs.getAccountCategory())));
        accountOpeningRequestDto.setPrimaryRelationshipManager(loanModel.getRelationshipOfficerCode());

        populateAccountParentAndSubLedgerIds(loanModel, accountOpeningRequestDto);

        return accountOpeningRequestDto;
    }

    public AccountRetrieverResponseDto.AccountValue getCustomerBranchCodeAndValidateAccountNumber(DisbursementAccountSourceEnum disbursementAccountSource, String accountNo, String customerId) {
        try {
            String accessToken = CommonUtil.getCurrentUserToken();
            ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                    .fetchAccountDetails(accountNo, accessToken);

            if (accountDetails.getBody() == null
                    || accountDetails.getBody().getValue() == null
                    || accountDetails.getBody().getValue().getBranchCode() == null) {
                String msg = String.format(
                        "Branch code missing for account [%s] during account booking",
                        accountNo);
                log.error(msg);
                throw new AccountOperationException(msg, HttpStatus.BAD_REQUEST);
             }
            String accountCustomerIdStr = accountDetails.getBody().getValue().getCustomerId();
            if (accountCustomerIdStr == null) {
                throw new BadRequestException("Account customer ID is null for account: " + accountNo);
            }

            if (disbursementAccountSource.equals(DisbursementAccountSourceEnum.SUSPENSE_ACCOUNT) || accountCustomerIdStr.equalsIgnoreCase("internal")) {
                return accountDetails.getBody().getValue();
            }

            UUID accountCustomerId = UUID.fromString(accountCustomerIdStr);
            if (!customerId.equals(accountCustomerId.toString())) {
                String msg = String.format(
                        "Account [%s] does not belong to customer [%s] during account booking",
                        accountNo, customerId);
                log.error(msg);
                throw new BadRequestException(msg);
            }

            return accountDetails.getBody().getValue();
        } catch (HttpClientErrorException e) {
            throw new AccountOperationException("Client error when fetching account details: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        }  catch (BadRequestException e) {
            throw  e;
        } catch (HttpServerErrorException e) {
            throw new AccountOperationException("Server error when fetching account details: " + e.getMessage(),
                    HttpStatus.EXPECTATION_FAILED);
        } catch (ResourceAccessException e) {
            throw new AccountOperationException("Network error when fetching account details: " + e.getMessage(),
                    HttpStatus.SERVICE_UNAVAILABLE);
        } catch (Exception e) {
            String msg = String.format(
                    "Unexpected error when fetching account details for account [%s]: %s",
                    accountNo, e.getMessage());
            log.error(msg, e);
            throw new AccountOperationException(msg, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private void populateAccountParentAndSubLedgerIds(LoanRequestModel loanModel,
            AccountOpeningRequestDto accountOpeningRequestDto) {
        populateAccountParentAndSubLedgerIdsInternal(loanModel.getProductId(), accountOpeningRequestDto);
    }

    /**
     * Overloaded method for LoanModel
     */
    private void populateAccountParentAndSubLedgerIds(LoanModel loanModel,
            AccountOpeningRequestDto accountOpeningRequestDto) {
        populateAccountParentAndSubLedgerIdsInternal(loanModel.getProductId(), accountOpeningRequestDto);
    }

    /**
     * Internal method to populate account parent and sub-ledger IDs from product ID
     */
    private void populateAccountParentAndSubLedgerIdsInternal(UUID productId,
            AccountOpeningRequestDto accountOpeningRequestDto) {
        try {
            ProductResponseDto product = productDetails.retrieveProductDetails(productId);

            if (product != null && product.getResponseData() != null) {
                accountOpeningRequestDto.setProductCode(product.getResponseData().getCode());

                List<AccountingEntryDto> accountingEntries = product.getResponseData().getAccountingEntries();

                if (accountingEntries != null) {
                    AccountingEntryDto.Ledger disbursementLedger = accountingEntries.stream()
                            .filter(entry -> entry.getAccountEvent() == AccountEventEnum.Disbursement)
                            .flatMap(entry -> entry.getAccountingEntryLedgers().stream())
                            .filter(ledger -> ledger.getType().equalsIgnoreCase("Debit"))
                            .findFirst().orElse(null);

                    accountOpeningRequestDto.setSubLedgerCode(disbursementLedger.getAccountNumber());

                    if (disbursementLedger.getAccountUUID() != null) {
                        accountOpeningRequestDto.setSubLedgerId(disbursementLedger.getAccountUUID().toString());
                    }

                    if (disbursementLedger.getParentLedgerId() != null) {
                        accountOpeningRequestDto.setParentLedgerId(disbursementLedger.getParentLedgerId().toString());

                    }

                    AccountRetrieverResponseDto.AccountValue account;

                    ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                            .fetchAccountDetails(disbursementLedger.getAccountNumber(),
                                    prependBearerToAccessToken(getCurrentUserToken()));

                    account = accountDetails.getBody().getValue();

                    accountOpeningRequestDto.setSubLedgerId(account.getAccountUUID().toString());

                    accountOpeningRequestDto.setParentLedgerId(account.getParentLedgerId().toString());

                    accountOpeningRequestDto.setParentLedgerCode(account.getParentLedgerCode());

                }
            }
        } catch (Exception ex) {
            log.warn("CommonUtil | populateAccountParentAndSubLedgerIds | Exception: {}", ex.getLocalizedMessage());

        }
    }

    public AccountUpdateRequestDto populateAccountUpdateParentLedgersAndNewProductCode(OverdraftContractDto overdraftContractDto, AccountUpdateRequestDto accountUpdateRequestDto) {
        try {
            ProductResponseDto product = productDetails.retrieveProductDetails(overdraftContractDto.getProductId());

            if (product != null && product.getResponseData() != null) {
                accountUpdateRequestDto.setOverDraftProductCode(product.getResponseData().getCode());

                List<AccountingEntryDto> accountingEntries = product.getResponseData().getAccountingEntries();

                if (accountingEntries != null) {
                    AccountingEntryDto.Ledger overDraftMappingLedger = accountingEntries.stream()
                            .filter(entry -> entry.getAccountEvent() == AccountEventEnum.OverdraftMapping)
                            .flatMap(entry -> entry.getAccountingEntryLedgers().stream())
                            .filter(ledger -> ledger.getType().equalsIgnoreCase("Debit"))
                            .findFirst().orElse(null);

                    if (overDraftMappingLedger.getParentLedgerId() != null) {
                        accountUpdateRequestDto.setParentLedgerId(overDraftMappingLedger.getParentLedgerId().toString());

                    }

                    AccountRetrieverResponseDto.AccountValue account;

                    ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                            .fetchAccountDetails(overDraftMappingLedger.getAccountNumber(),
                                    prependBearerToAccessToken(getCurrentUserToken()));

                    account = accountDetails.getBody().getValue();

                    accountUpdateRequestDto.setParentLedgerId(account.getParentLedgerId().toString());

                    accountUpdateRequestDto.setParentLedgerCode(account.getParentLedgerCode());

                    accountUpdateRequestDto.setParentLedgerName(account.getParentLedgerName());

                }
            }

        } catch (Exception ex) {
            log.warn("CommonUtil | populateAccountParentAndSubLedgerIds | Exception: {}", ex.getLocalizedMessage());

        }
        return accountUpdateRequestDto;
    }

    public ObjectNode getChangedFieldsV2(LoanDto original, LoanDto updated) throws JsonProcessingException {
        // Convert LoanDto objects to JsonNode
        JsonNode originalJson = mapper.valueToTree(original);
        JsonNode updatedJson = mapper.valueToTree(updated);

        // Create ObjectNodes for old_data and new_data
        ObjectNode oldData = mapper.createObjectNode();
        ObjectNode newData = mapper.createObjectNode();

        // Iterate over the fields and compare
        Iterator<Map.Entry<String, JsonNode>> fields = originalJson.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            String fieldName = entry.getKey();
            JsonNode originalValue = entry.getValue();
            JsonNode updatedValue = updatedJson.get(fieldName);

            if (!originalValue.equals(updatedValue)) {
                oldData.set(fieldName, originalValue);
                newData.set(fieldName, updatedValue);
            }
        }

        // Handle fields that are present in the updatedJson but not in the originalJson
        Iterator<Map.Entry<String, JsonNode>> updatedFields = updatedJson.fields();
        while (updatedFields.hasNext()) {
            Map.Entry<String, JsonNode> entry = updatedFields.next();
            String fieldName = entry.getKey();
            if (!originalJson.has(fieldName)) {
                oldData.set(fieldName, NullNode.getInstance());
                newData.set(fieldName, entry.getValue());
            }
        }

        // Create the final response object
        ObjectNode response = mapper.createObjectNode();
        response.set("oldData", oldData);
        response.set("newData", newData);

        return response;
    }

    public static String convertDateString(String dateString) {
        // Define the input date format
        DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss zzz yyyy", Locale.ENGLISH);

        // Parse the input string to LocalDateTime
        LocalDateTime dateTime = LocalDateTime.parse(dateString, inputFormatter);

        // Define the output format
        DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        // Format the LocalDateTime to the desired output format
        return dateTime.format(outputFormatter);
    }

    public static String prependBearerToAccessToken(String accessToken) {
        return "Bearer " + accessToken;
    }

    @Async("asyncTaskExecutor")
    public void logLoanActivities(UUID loanId, String state, String comment, UserProfileDto user,
            String nextAction, LoanActivityRepository loanActivityRepository) {
        try {
            CompletableFuture.runAsync(() -> {
                LoanActivityModel loanActivityModel = new LoanActivityModel();
                loanActivityModel.setCreatedBy(user.getFirstname() + " " + user.getLastname());
                loanActivityModel.setLoanId(loanId);
                loanActivityModel.setDateCreated(getCurrentTimestamp());
                loanActivityModel.setAction(state);
                loanActivityModel.setNextAction(nextAction);
                loanActivityModel.setCreatedById(user.getId());
                loanActivityModel.setLastModifiedBy(user.getUsername());
                loanActivityModel.setLastModifiedById(user.getId());
                loanActivityModel.setLastModifiedDate(getCurrentTimestamp());
                loanActivityModel.setCommentText(comment);
                loanActivityModel.setTenantId(user.getTenant_id());

                LoanActivityModel response = loanActivityRepository.save(loanActivityModel);
                try {
                    log.info("CommonUtil | logLoanActivities | Persisted | object: {}",
                            mapper.writeValueAsString(response));
                } catch (JsonProcessingException e) {
                    log.error("CommonUtil | logLoanActivities | Exception: {}", e.getLocalizedMessage());
                }
            });
            CompletableFuture.completedFuture(null);
        } catch (Exception e) {
            log.error("CommonUtil | logLoanActivities | Exception: {}", e.getLocalizedMessage());

        }

    }

    private BigDecimal retrieveGlobalObligorLimit(String token, String customerCategory) {
        try {
            return retrieveProductDetails.retrieveGlobalObligorLimit(customerCategory, "Bearer " + token);
        } catch (Exception e) {
            log.error("Failed to retrieve global obligor limit", e);
            throw new ObligorLimitException("Failed to retrieve global obligor limit", e);
        }
    }
    private BigDecimal retrieveIndividualObligorLimit(String customerId, String token) {
        try {
            log.debug("Fetching individual obligor limit for customer: {}", customerId);

            IndividualObligorResponse response = retrieveProductDetails
                    .fetchIndividualObligorLimit(customerId, "Bearer " + token);

            if (response != null && response.isStatus() && response.getResponseData() != null) {
                BigDecimal limit = response.getResponseData().getIndividualObligorLimit();
                if (limit != null && limit.compareTo(BigDecimal.ZERO) > 0) {
                    return limit;
                }
            }

            log.debug("No individual obligor limit found via API for customer: {}", customerId);
            return null;

        } catch (Exception e) {
            log.warn("Failed to retrieve individual obligor limit for customer: {} - {}",
                    customerId, e.getMessage());
            return null;
        }
    }

    public BigDecimal determineApplicableObligorLimit(String customerId, String token, String customerCategory) {
        BigDecimal individualLimit = retrieveIndividualObligorLimit(customerId, token);
        if (individualLimit != null) {
            log.info("Using individual obligor limit set on  customer: {} - Amount: {}",
                    customerId, individualLimit);
            return individualLimit;
        }

        BigDecimal globalLimit = retrieveGlobalObligorLimit(token, customerCategory);
        if (globalLimit != null) {
            log.info("Using global obligor limit for customer: {} - Amount: {}",
                    customerId, globalLimit);
            return globalLimit;
        }

        log.warn("No obligor limit found for customer: {} - neither individual nor global", customerId);
        return null;
    }

    private String formatAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.CEILING).toString();
    }

    public void customerWithinAllowedObligorLimit(LoanDto loanDto, BigDecimal obligorLimit,
                                                  boolean isALoanBookingRequest) {
        String customerId = "";
        if (loanDto != null && loanDto.getCustomerId() != null) {
            customerId = loanDto.getCustomerId();

            BigDecimal totalLoanObligation = calculateTotalCustomerLoanObligation(customerId, loanRepository,
                    overdraftContractRepository);

            BigDecimal requestedPrincipal;
            if (isALoanBookingRequest) {
                requestedPrincipal = loanDto.getPrincipal();
            } else {
                requestedPrincipal = loanDto.getDisburseAmount() != null ? loanDto.getDisburseAmount()
                        : BigDecimal.ZERO;
            }

//            BigDecimal totalAfterNewLoan = totalLoanObligation.add(requestedPrincipal);

            log.info("Obligor Limit used: {}", obligorLimit);
            log.info("Requested Principal: {}", requestedPrincipal);
            log.info("Total Obligation of the customer: {}", totalLoanObligation );

            Optional<CustomerObligorLimitModel> customerObligorLimitModel = customerObligorLimitRepository
                    .findByCustomerId(loanDto.getCustomerId());

            if (customerObligorLimitModel.isPresent()) {
                obligorLimit = customerObligorLimitModel.get().getObligorLimit();

                // TODO: Include customer group obligor limit when a customer group is created
            }

            BigDecimal remainingBalance = obligorLimit.subtract(totalLoanObligation);
            log.info("Remaining Balance : {}", remainingBalance);

            if (requestedPrincipal.compareTo(remainingBalance) > 0) {
                String errorMessage = String.format(
                        "Customer's total loan obligation exceeds the allowed obligor limit. " +
                                "Configured obligor limit: '%s', Current obligations: '%s', " +
                                "Requested amount: '%s', Total after new loan: '%s'. " +
                                "Please reduce the principal amount to proceed.",
                        formatAmount(obligorLimit),
                        formatAmount(totalLoanObligation),
                        formatAmount(requestedPrincipal),
                        formatAmount(remainingBalance)
                );
                throw new InsufficientFundsException(errorMessage);
            }
        } else {
            throw new InsufficientFundsException("An error occurred: CustomerId missing!");
        }
    }

    public BigDecimal calculateTotalCustomerLoanObligation(
            String customerId, LoanRepository loanRepository,
            OverdraftContractRepository overdraftContractRepository) {

        List<LoanStatus> loanStatuses = List.of(LoanStatus.DISBURSED);
        List<LoanActivityState> loanActivityStates = List.of(
                LoanActivityState.APPROVED,
                LoanActivityState.NON_PERFORMING,
                LoanActivityState.PERFORMING
        );

//        BigDecimal totalLoans = loanRepository.findByCustomerIdAndRequestStatusAndIsLoanRecord(
//                customerId, RequestStatusEnum.ACTIVE, true).stream()
//                .map(loan -> getPrincipalBalance(loan.getLoanAccount()))
//                .reduce(BigDecimal.ZERO, BigDecimal::add);


        BigDecimal totalLoans = loanRepository
                .findAllByCustomerIdAndStatusInAndRequestStatusAndApplicationStageIn(customerId,
                        loanStatuses, RequestStatusEnum.ACTIVE, loanActivityStates).stream()
                .map(LoanModel::getPrincipal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOverdraft = overdraftContractRepository.findAllByCustomerId(UUID.fromString(customerId))
                .stream().filter(overdraft -> overdraft.getStatus() == OverdraftContractStatus.ACTIVE)
                .map(OverdraftContractModel::getTotalPrincipal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return totalLoans.add(totalOverdraft);

    }

    public static String safeUUIDConverter(UUID source) {
        if (source == null) {
            return null;
        }
        return source.toString();
    }

    public static Integer convertCustomTenorToDays(LoanCustomTenorPeriod customTenor) {
        return switch (customTenor) {
            case DAYS ->
                DAY_VALUE;
            case WEEKS ->
                DAYS_IN_WEEK;
            case MONTHS ->
                DAYS_IN_MONTH;
            case QUARTERS ->
                MONTHS_IN_QUARTER * DAYS_IN_MONTH;
            case YEARS ->
                DAYS_IN_MONTH * MONTHS_IN_YEAR;
        };
    }

    public boolean validatePortfolio(ProductResponseDto product, LoanDto loan, boolean updateBalance){
        boolean isValidationSuccess = true;

        BigDecimal portfolioLimit = extractPortfolioLimit(product);
        if(portfolioLimit.equals(BigDecimal.ZERO)){
            return isValidationSuccess;
        }

        log.info("The portfolio limit for product Id: {} is {}", product.getResponseData().getId(), portfolioLimit);

        List<String> loanAccountNumbers = loanRepository.findAllLoanAccountNumbersByProductId(product.getResponseData().getId());

        BigDecimal sumOfAllClearBalances = accountsRepository.getTotalClearBalance(loanAccountNumbers);
        log.info("Total clear balances for this product id: {} is: {}", product.getResponseData().getId(), sumOfAllClearBalances);

        if(sumOfAllClearBalances == null){
            sumOfAllClearBalances = BigDecimal.ZERO;
        }else{
            sumOfAllClearBalances = sumOfAllClearBalances.abs();
        }
        if (updateBalance) {
            BigDecimal amountToAdd = loan.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING)
                    ? loan.getDisburseAmount() : loan.getPrincipal();
            sumOfAllClearBalances = sumOfAllClearBalances.add(amountToAdd);
        }else{
            sumOfAllClearBalances = sumOfAllClearBalances.add(loan.getPrincipal());
        }
        log.info("CommonUtil  | validatePortfolioLimit | Product ID: {} | Loan Request Type: {} | Set portfolio Limit: {} | Consumed portfolio: {}",
                loan.getProductId(), loan.getLoanRequestType(), portfolioLimit,sumOfAllClearBalances);

        if (portfolioLimit.compareTo(BigDecimal.ZERO) > 0 && sumOfAllClearBalances.compareTo(portfolioLimit) > 0) {
            isValidationSuccess = false; // Portfolio limit exceeded
        }

        return isValidationSuccess;
    }

    public boolean validatePortfolioLimit(ProductResponseDto product, LoanDto loan, boolean updateBalance) {
        boolean isValidationSuccess = true;

        Optional<ConsumedPortfolioModel> portfolioModelOptional = consumedPortfolioRepo.findByProductIdAndStatus(loan.getProductId(), "ACTIVE");

        if (portfolioModelOptional.isPresent()) {
            ConsumedPortfolioModel portfolioModel = portfolioModelOptional.get();
            BigDecimal portfolioLimit = extractPortfolioLimit(product);

            log.info("CommonUtil | validatePortfolioLimit | portfolioLimit: {}", portfolioLimit);

            BigDecimal newConsumedValue = portfolioModel.getConsumedValue();
            if (updateBalance) {
                if (loan.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING)) {
                    newConsumedValue = portfolioModel.getConsumedValue().add(loan.getDisburseAmount());
                } else {
                    newConsumedValue = portfolioModel.getConsumedValue().add(loan.getPrincipal());
                }
                log.info("CommonUtil | validatePortfolioLimit | Product ID: {} | Loan Request Type: {} | Set portfolio Limit: {} | Consumed portfolio: {}",
                        loan.getProductId(), loan.getLoanRequestType(), portfolioLimit, portfolioModel.getConsumedValue());
            }

            if (portfolioLimit.compareTo(BigDecimal.ZERO) > 0 && newConsumedValue.compareTo(portfolioLimit) > 0) {
                isValidationSuccess = false; // Portfolio limit exceeded
            }
            portfolioModel.setConsumedValue(newConsumedValue);
            portfolioModel.setDateComputed(Timestamp.from(Instant.now()));
            consumedPortfolioRepo.save(portfolioModel);
        }

        return isValidationSuccess;
    }

    private BigDecimal extractPortfolioLimit(ProductResponseDto product) {
        String portfolioLimitStr = Optional.ofNullable(product)
                .map(ProductResponseDto::getResponseData)
                .map(ProductResponseDto.ProductDataDto::getPortfolioLimit)
                .orElse("0");

        return new BigDecimal(portfolioLimitStr);
    }

    public AdditionalFacilityDetailsModel associateAdditionalDetailsToLoan(
            AdditionalFacilityDetailsModel additionalFacilityDetails, UUID requestId) {
        try {
            additionalFacilityDetails.setRequestId(requestId);
            return additionalFacilityDetailsRepo.save(additionalFacilityDetails);
        } catch (Exception e) {
            log.error("CommonUtil | associateAdditionalDetailsToLoan | Exception: {}", e.getLocalizedMessage());

            return null;
        }
    }

    public static AdditionalFacilityDetailsModel updateAdditionalDetails(
            AdditionalFacilityDetailsModel newAdditionalDetails,
            AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo, UUID requestId) {
        AtomicReference<AdditionalFacilityDetailsModel> additionalFacilityUpdate = new AtomicReference<>(
                new AdditionalFacilityDetailsModel());
        additionalFacilityDetailsRepo.findByRequestId(requestId)
                .forEach(additionalDetails -> {
                    additionalDetails.setBusinessLines(newAdditionalDetails.getBusinessLines());
                    additionalDetails.setLegalStatus(newAdditionalDetails.getLegalStatus());
                    additionalDetails.setSubSector(newAdditionalDetails.getSubSector());
                    additionalDetails.setRelationshipType(newAdditionalDetails.getRelationshipType());
                    additionalFacilityUpdate.set(additionalFacilityDetailsRepo.save(additionalDetails));
                });

        return additionalFacilityUpdate.get();
    }

    public static int convertLoanTenorToRepaymentFrequencyPeriod(LoanModel loanDetails) {
        // Calculate effective interest rate
        log.info("loanRepaymentFrequency: {}", loanDetails.getRepaymentFrequency());
        log.info("loanTenorPeriod: {}", loanDetails.getTenorPeriod());
        log.info("tenorValue: {}", loanDetails.getTenorValue());

        int tenorInRepaymentFrequencyPeriod = 0;

        if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.CUSTOM)) {
            int customTenorValue = loanDetails.getCustomTenor();

            LoanCustomTenorPeriod customTenorDuration = loanDetails.getCustomTenorDuration();

            // Convert the loan tenor to days for comparison
            int loanTenorInDays = convertLoanTenorInDays(loanDetails.getTenorValue(), loanDetails.getTenorPeriod());

            // Convert custom tenor to days
            int customTenorInDays = convertCustomTenorInDays(customTenorValue, customTenorDuration);

            if (customTenorInDays == 0) {
                throw new BadRequestException("Custom tenor Value cannot be zero. Kindly review your configuration");
            }
            // Calculate the total repayment periods
            tenorInRepaymentFrequencyPeriod = loanTenorInDays / customTenorInDays;
            double fractionalPart = (double) loanTenorInDays / customTenorInDays;
            double leftOverValue = fractionalPart - tenorInRepaymentFrequencyPeriod;

            if (tenorInRepaymentFrequencyPeriod == 0 && leftOverValue < 0.4) {
                throw new BadRequestException("Invalid custom repayment configuration: The loan tenor is shorter than the repayment frequency.");
            }

            if (leftOverValue > 0.4) {
                tenorInRepaymentFrequencyPeriod = tenorInRepaymentFrequencyPeriod + 1;
            }

            log.info("Custom repayment frequency calculated total periods: {}", tenorInRepaymentFrequencyPeriod);

        } else {

            switch (loanDetails.getTenorPeriod()) {
                case HOURS -> {
                    switch (loanDetails.getRepaymentFrequency()) {
                        case DAILY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() / CommonUtil.HOURS_IN_DAY;
                        case WEEKLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_WEEK * CommonUtil.HOURS_IN_DAY);
                        case MONTHLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_MONTH * CommonUtil.HOURS_IN_DAY);
                        case QUARTERLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER * CommonUtil.HOURS_IN_DAY);
                        case BI_ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR * CommonUtil.HOURS_IN_DAY);
                        case ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR * CommonUtil.HOURS_IN_DAY);
//                    case CUSTOM -> tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
//                            * convertCustomTenorToDays(loanDetails.getCustomTenorDuration())
//                            * loanDetails.getCustomTenor() * (CommonUtil.HOURS_IN_DAY);
                    }
                }
                case DAYS -> {
                    switch (loanDetails.getRepaymentFrequency()) {
                        case DAILY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue();
                        case WEEKLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() / CommonUtil.DAYS_IN_WEEK;
                        case MONTHLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                        case QUARTERLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                        case BI_ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR);
                        case ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
//                    case CUSTOM -> tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
//                            * (convertCustomTenorToDays(loanDetails.getCustomTenorDuration())
//                                    * loanDetails.getCustomTenor());
                    }
                }

                case WEEKS -> {
                    switch (loanDetails.getRepaymentFrequency()) {
                        case DAILY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.DAYS_IN_WEEK;
                        case WEEKLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue();
                        case MONTHLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() / CommonUtil.WEEKS_IN_MONTH;
                        case QUARTERLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                        case BI_ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR);
                        case ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue()
                                    / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
//                    case CUSTOM -> tenorInRepaymentFrequencyPeriod = (loanDetails.getTenorValue()
//                            * (convertCustomTenorToDays(loanDetails.getCustomTenorDuration())
//                                    * loanDetails.getCustomTenor()))
//                            / CommonUtil.DAYS_IN_WEEK;
                    }
                }
                case MONTHS -> {
                    switch (loanDetails.getRepaymentFrequency()) {
                        case DAILY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.DAYS_IN_MONTH;
                        case WEEKLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.WEEKS_IN_MONTH;
                        case MONTHLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue();
                        case QUARTERLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() / CommonUtil.MONTHS_IN_QUARTER;
                        case BI_ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() / CommonUtil.MONTHS_IN_HALF_YEAR;
                        case ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() / CommonUtil.MONTHS_IN_YEAR;
//                    case CUSTOM -> tenorInRepaymentFrequencyPeriod = (loanDetails.getTenorValue()
//                            * (convertCustomTenorToDays(loanDetails.getCustomTenorDuration())
//                                    * loanDetails.getCustomTenor()))
//                            / CommonUtil.DAYS_IN_MONTH;

                    }
                }
                case YEARS -> {
                    switch (loanDetails.getRepaymentFrequency()) {
                        case DAILY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.DAYS_IN_YEAR;
                        case WEEKLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.WEEKS_IN_YEAR;
                        case MONTHLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.MONTHS_IN_YEAR;
                        case QUARTERLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.QUARTERS_IN_YEAR;
                        case BI_ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue() * CommonUtil.HALFS_IN_YEAR;
                        case ANNUALLY ->
                            tenorInRepaymentFrequencyPeriod = loanDetails.getTenorValue();
//                    case CUSTOM -> tenorInRepaymentFrequencyPeriod = (loanDetails.getTenorValue()
//                            * convertCustomTenorToDays(loanDetails.getCustomTenorDuration())
//                            * loanDetails.getCustomTenor()) / CommonUtil.DAYS_IN_YEAR;
                    }
                }
            }
        }

        log.info("final tenor: {}", tenorInRepaymentFrequencyPeriod);
        return tenorInRepaymentFrequencyPeriod;
    }

    @Nullable
    public List<String> getCustomerNotificationEmailAddresses(RequestBodyWrapperDto request) {
        List<String> notificationEmails;
        try {
            if (Boolean.TRUE.equals(request.getLoan().getIsDisburseNotificationReq())) {
                if (request.getLoan().getEmails() == null || request.getLoan().getEmails().isEmpty()) {
                    ResponseEntity<CustomerProfileResponseDto> response = customerManagementClient.fetchCustomerProfile(
                            request.getLoan().getCustomerId(), "Bearer " + CommonUtil.getCurrentUserToken());
                    if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                        Optional<ProfileDto> profileDtoOptional = Optional.ofNullable(response.getBody().getCustomerProfile())
                                .map(CustomerProfileResponseDto.CustomerProfileDto::getCustomer_profiles)
                                .filter(profiles -> profiles != null && !profiles.isEmpty())
                                .flatMap(profiles -> Optional.ofNullable(profiles.get(0)));

                        if (profileDtoOptional.isPresent()) {
                            ProfileDto profile = profileDtoOptional.get();
                            notificationEmails = Collections.singletonList(CommonUtil.containsValidEmail(profile.getEmail())
                                    ? profile.getEmail() : CommonUtil.containsValidEmail(profile.getEmailAddress()) ? profile.getEmailAddress()
                                    : CommonUtil.containsValidEmail(profile.getMailingAddress()) ? profile.getMailingAddress() : null);
                            return notificationEmails;
                        }
                    }
                } else {
                    return request.getLoan().getEmails();
                }
            }
        } catch (Exception exception) {
            log.error(
                    "CommonUtil | getCustomerNotificationEmailAddresses | Exception occurred fetching customer profile: {}",
                    exception.getLocalizedMessage());
        }
        return null;
    }


    public static long getRemainingTenorInDays(LoanModel loanModel,
            List<LoanRepaymentScheduleModel> repaymentScheduleModels) {

        Optional<LoanRepaymentScheduleModel> result = repaymentScheduleModels.stream()
                .max(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate));
        if (result.isPresent()) {
            LocalDate loanDueDate = result.get().getDueDate();
            LocalDate today = LocalDate.now();

            return ChronoUnit.DAYS.between(today, loanDueDate) > 0 ? ChronoUnit.DAYS.between(today, loanDueDate) : 0;
        } else {
            // Handle the case where there's no repayment schedule
            return 0;
        }
    }

    public static int convertRemainingRepaymentFrequencyToTenorInDays(int remainingRepaymentPeriods,
            LoanRepaymentFrequency repaymentFrequency, LoanCustomTenorPeriod customTenorDuration) {
        return switch (repaymentFrequency) {
            case DAILY ->
                remainingRepaymentPeriods * CommonUtil.DAY_VALUE;
            case WEEKLY ->
                remainingRepaymentPeriods * CommonUtil.DAYS_IN_WEEK;
            case MONTHLY ->
                remainingRepaymentPeriods * CommonUtil.DAYS_IN_MONTH;
            case QUARTERLY ->
                remainingRepaymentPeriods * CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER;
            case BI_ANNUALLY ->
                remainingRepaymentPeriods * CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR;
            case ANNUALLY ->
                remainingRepaymentPeriods * CommonUtil.DAYS_IN_YEAR;
            case CUSTOM ->
                remainingRepaymentPeriods * getCustomPeriodInDays(customTenorDuration);
        };
    }

    public static int getCustomPeriodInDays(LoanCustomTenorPeriod customTenorDuration) {
        return switch (customTenorDuration) {
            case DAYS ->
                CommonUtil.DAY_VALUE;
            case WEEKS ->
                CommonUtil.DAYS_IN_WEEK;
            case MONTHS ->
                CommonUtil.DAYS_IN_MONTH;
            case QUARTERS ->
                CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER;
            case YEARS ->
                CommonUtil.DAYS_IN_YEAR;
        };
    }

    public static int getLoanTenorInDays(LoanTenorPeriod loanTenorPeriod) {
        return switch (loanTenorPeriod) {
            case HOURS ->
                CommonUtil.HOURS_IN_DAY;
            case DAYS ->
                CommonUtil.DAY_VALUE;
            case WEEKS ->
                CommonUtil.DAYS_IN_WEEK;
            case MONTHS ->
                CommonUtil.DAYS_IN_MONTH;
            case YEARS ->
                CommonUtil.DAYS_IN_YEAR;
        };
    }

    public static int convertLoanTenorInDays(int tenorValue, LoanTenorPeriod loanTenorPeriod) {
        switch (loanTenorPeriod) {
            case HOURS:
                return tenorValue / CommonUtil.HOURS_IN_DAY;
            case DAYS:
                return tenorValue;
            case WEEKS:
                return tenorValue * CommonUtil.DAYS_IN_WEEK;
            case MONTHS:
                return tenorValue * CommonUtil.DAYS_IN_MONTH;
            case YEARS:
                return tenorValue * CommonUtil.DAYS_IN_MONTH * MONTHS_IN_YEAR;
            default:
                throw new IllegalArgumentException("Invalid tenor period: " + loanTenorPeriod);
        }
    }

    public static int convertCustomTenorInDays(int customTenorValue, LoanCustomTenorPeriod customLoanTenorPeriod) {
        switch (customLoanTenorPeriod) {
            case DAYS:
                return customTenorValue;
            case WEEKS:
                return customTenorValue * CommonUtil.DAYS_IN_WEEK;
            case MONTHS:
                return customTenorValue * CommonUtil.DAYS_IN_MONTH;
            case QUARTERS:
                return customTenorValue * DAYS_IN_MONTH * MONTHS_IN_QUARTER;
            case YEARS:
                return customTenorValue * CommonUtil.DAYS_IN_MONTH * MONTHS_IN_YEAR;
            default:
                throw new IllegalArgumentException("Invalid tenor period: " + customLoanTenorPeriod);
        }
    }

    public static BigDecimal computeLoanInterestRate(LoanDto loanDto) {
        try {
            return loanDto.getBaseInterestRate().add(loanDto.getInterestRateSpread());
        } catch (Exception e) {
            log.error("CommonUtil | computeLoanInterestRate | Error: {}", e.getLocalizedMessage());
        }
        return BigDecimal.ZERO;
    }

    public static void validateCustomerKYCProfile(RequestBodyWrapperDto request,
            CustomerProfileRetrieverService customerProfileRetrieverService) {

        if (!request.getLoan().getIsPlacement()) {
            if (request.getLoan().getSkipCustomerKYCValidation()) {
                return;
            }

            CustomerProfileResponseDto.CustomerProfileDto customerProfileDto = null;
            //Validate an throw for validation error.
            try {
                customerProfileDto = customerProfileRetrieverService
                        .retrieveCustomerProfile("", request.getLoan().getCustomerId());
            } catch (Exception ex) {
                log.warn("unable to retrieve customer details" + ex.getMessage());
                throw new BadRequestException(
                        "Unable to retrieve customer details: " + ex.getMessage()
                );
            }

            if (customerProfileDto != null) {
                validateCustomerKYC(customerProfileDto);
            }
        }
    }

    public static String getStackTraceAsString(Throwable throwable, int maxDepth) {
        // Create a StringWriter to capture the stack trace
        StringWriter sw = new StringWriter();
        // Wrap it with a PrintWriter
        PrintWriter pw = new PrintWriter(sw);

        // Print the stack trace into the PrintWriter
        StackTraceElement[] stackTrace = throwable.getStackTrace();
        int depth = Math.min(stackTrace.length, maxDepth);

        pw.println(throwable.toString()); // Print the exception message
        for (int i = 0; i < depth; i++) {
            pw.println("\tat " + stackTrace[i]);
        }
        if (stackTrace.length > maxDepth) {
            pw.println("\t... " + (stackTrace.length - maxDepth) + " more");
        }

        // Return the stack trace as a string
        return sw.toString();
    }

    public BigDecimal calculateTotalLoanRepaymentAmount(List<LoanRepaymentScheduleModel> repaymentSchedules) {
        BigDecimal totalPrincipleAmount = BigDecimal.ZERO;
        BigDecimal totalInterestAmount = BigDecimal.ZERO;
        if (!repaymentSchedules.isEmpty()) {
            totalPrincipleAmount = repaymentSchedules.stream()
                    .map(LoanRepaymentScheduleModel::getPrincipal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            totalInterestAmount = repaymentSchedules.stream()
                    .map(LoanRepaymentScheduleModel::getInterest)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        return totalPrincipleAmount.add(totalInterestAmount);
    }

    public void updatePastDueRepaymentsStatus(List<LoanRepaymentScheduleModel> repaymentScheduleModelList, LoanRepaymentStatus repaymentStatus) {
        Set<LoanRepaymentStatus> repaymentStatuses = new HashSet<>();
        repaymentStatuses.add(LoanRepaymentStatus.DUE);
        repaymentStatuses.add(LoanRepaymentStatus.LATE);
        repaymentStatuses.add(LoanRepaymentStatus.PARTIALLY_PAID);

        for (LoanRepaymentScheduleModel model : repaymentScheduleModelList) {
            if (repaymentStatuses.contains(model.getPaymentStatus())
                    || (!model.getPaymentStatus().equals(LoanRepaymentStatus.PAID) && model.getDueDate().isBefore(LocalDate.now()))) {
                model.setPaymentStatus(repaymentStatus);
                model.setDeleted(true);
                repaymentScheduleRepository.save(model);
            }
        }

    }

    public String getUserFullName(UserProfileDto user) {
        if (user.getFirstname() != null && user.getLastname() != null) {
            return user.getFirstname() + " " + user.getLastname();
        }
        return user.getFirstname();
    }

    public UserProfileDto[] fetchAllUsersByPermission(final String userPermission) {
        String token = CommonUtil.getCurrentUserToken();
        log.info("fetchAllUsersByPermission | token: {}", token);
        UserProfileDto[] users = retrieveAllUsersByPermissionService.fetchAllUsersByPermission(userPermission, token);
        return users;
    }

    public static boolean acquireLock(String lockKey, String lockValue, long expireTime, TimeUnit timeUnit, RedisTemplate<String, String> redisTemplate) {
        try {
            Boolean success = redisTemplate.opsForValue().setIfAbsent(lockKey, lockValue, expireTime, timeUnit);
            if (Boolean.TRUE.equals(success)) {
                return true;
            }
        } catch (RedisConnectionFailureException ex) {
            log.warn("Unable to connect to Redis, proceeding without lock. Reason: {}", ex.getMessage());
            return true;
        } catch (DataAccessException ex) {
            log.error("Redis operation failed: {}", ex.getMessage());
            return false;
        }
        return false;
    }

    public static void releaseLock(String lockKey, String lockValue, RedisTemplate<String, String> redisTemplate) {
        String luaScript = "if redis.call('get', KEYS[1]) == ARGV[1] then "
                + "return redis.call('del', KEYS[1]) "
                + "else return 0 end";

        try {
            redisTemplate.execute((RedisCallback<Long>) connection -> connection.eval(
                    luaScript.getBytes(),
                    ReturnType.INTEGER,
                    1,
                    lockKey.getBytes(),
                    lockValue.getBytes()
            ));
        } catch (RedisConnectionFailureException ex) {
            log.warn("Unable to connect to Redis, skipping lock release. Reason: {}", ex.getMessage());
        } catch (DataAccessException ex) {
            log.error("Redis operation failed: {}", ex.getMessage());
        }
    }

    public AccountRetrieverResponseDto fetchAccountDetails(String accountNumber) {
        try {
            log.info("Fetching account details for : {}", accountNumber);

            // get account details
            ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                    .fetchAccountDetails(accountNumber,
                            CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));

            log.info("Successfully fetched account details for : {}", accountNumber);

            return Optional.ofNullable(accountDetails.getBody())
                    .map(body -> {
                        if (body.getValue() == null || body.getValue().getAvailableBalance() == null) {
                            throw new AccountOperationException(body.getErrorMessage(),
                                    HttpStatus.UNPROCESSABLE_ENTITY);
                        }
                        return body;
                    })
                    .orElseThrow(() -> new AccountOperationException("Unable to fetch account details",
                    HttpStatus.UNPROCESSABLE_ENTITY));

        } catch (HttpClientErrorException e) {
            throw new AccountOperationException("Client error when fetching account details: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        } catch (HttpServerErrorException e) {
            throw new AccountOperationException("Server error when fetching account details: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        } catch (ResourceAccessException e) {
            throw new AccountOperationException("Network error when fetching account details: " + e.getMessage(),
                    HttpStatus.SERVICE_UNAVAILABLE);
        } catch (Exception e) {
            throw new AccountOperationException("An unexpected error occurred: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public static List<LocalDate> getDatesBetween(
            LocalDate startDate, LocalDate endDate) {
        if (startDate.isAfter(endDate)) {
            return List.of();
        }
        return startDate.datesUntil(endDate)
                .collect(Collectors.toList());
    }

    public static int bigDecimalFuzzyCompare(BigDecimal value1, BigDecimal value2, BigDecimal epsilon) {
        if (value1 == null || value2 == null || epsilon == null) {
            throw new IllegalArgumentException("Values and epsilon cannot be null");
        }

        // Calculate the absolute difference
        BigDecimal difference = value1.subtract(value2).abs();

        //Difference should be an absolute value
        difference = difference.abs();

        // If the difference is within the epsilon, treat the values as equal
        if (difference.compareTo(epsilon) <= 0) {
            return 0;
        }

        // If not approximately equal, do a regular compare
        return value1.compareTo(value2);
    }

    public static LocalDate getLocalDate(Timestamp timestamp) {
        try {
            return timestamp.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        } catch (Exception e) {
            throw new BadRequestException("Invalid date provided for a scheduled interest value date.");
        }
    }

    public static void updateConsumedPortfolioLimit(LoanDto loan, ConsumedPortfolioRepo consumedPortfolioRepo) {
        Optional<ConsumedPortfolioModel> consumedPortfolioModel = consumedPortfolioRepo.findByProductIdAndStatus(loan.getProductId(), "ACTIVE");
        if (consumedPortfolioModel.isPresent()) {

            ConsumedPortfolioModel portfolioModel = consumedPortfolioModel.get();
            BigDecimal updatedConsumedValue = portfolioModel.getConsumedValue()
                    .subtract(loan.getPrincipal());

            portfolioModel.setConsumedValue(updatedConsumedValue);

            consumedPortfolioRepo.save(portfolioModel);
        }
    }

    public void closePaidOffLoans(UUID loanId, String loanAccount) {

        try {
            String accessToken = CommonUtil.getCurrentUserToken();

            LoanModel loan = loanRepository.findById(loanId).get();

            // get loan accountUUID from loan account number
            ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                    .fetchAccountDetails(loanAccount,
                            CommonUtil.prependBearerToAccessToken(accessToken));

            log.info("Close paid off loan | Account Details: {}",
                    mapper.writeValueAsString(accountDetails));

            AccountRetrieverResponseDto.AccountValue account = accountDetails.getBody().getValue();

            if (account == null) {
                // throw new NotFoundException("Account not found");

                log.warn("Close paid off loan | error | loan account {} not found for closure",
                        loanAccount);
            }

            //Only close loan accounts if the loan account balance is equal to zero
            if (bigDecimalFuzzyCompare(account.getAvailableBalance(), BigDecimal.ZERO, BigDecimal.valueOf(0.01)) <= 0) {
                loan.setStatus(LoanStatus.CLOSED_PAID_OFF);
                loan.setApplicationStage(LoanActivityState.CLOSED);
                loanRepository.save(loan);

//                UUID accountUUID = accountDetails.getBody().getValue().getAccountUUID();
//
//                // set account to post no debit
//                AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
//                accountUpdateRequestDto.setAccountUuid(accountUUID.toString());
//                accountUpdateRequestDto.setPnd(true);
//                accountUpdateRequestDto.setPnc(true);
//
//                log.info("EodActivitiesService | Set account to close paid off loan account: {}",
//                        mapper.writeValueAsString(accountUpdateRequestDto));
//                ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
//                        .updateAccount(accountUpdateRequestDto, accessToken);

                // set account to complete closure
                AccountClosureRequestDto accountClosureRequestDto = new AccountClosureRequestDto();
                accountClosureRequestDto.setAccountNo(loanAccount);
                accountClosureRequestDto.setLastModifiedBy(account.getApprovedBy());
                log.info("EodActivitiesService | Complete closure of loan account: {}",
                        mapper.writeValueAsString(accountClosureRequestDto));
                ResponseEntity<AccountClosureResponseDto> accountClosureResponse = accountManagementClient.closeAccount(accountClosureRequestDto, accessToken);
            } else {
                log.warn("Loan account number: {} cannot be closed as the balance is not fully paid off. Remaining balance: {}",
                        loanAccount, account.getAvailableBalance());

            }

        } catch (Exception e) {
            log.error("EodActivitiesService | close paid off loan | Error setting account status to close : {}",
                    e.getMessage());
        }

    }

    public static List<PerfomanceConfigurationEnum> convertEnum(List<LoanFilterRecordStatus> loanStatuses) {
        return loanStatuses == null ? new ArrayList<>()
                : loanStatuses.stream()
                        .map(state -> switch (state) {
                    case PERFORMING ->
                        PerfomanceConfigurationEnum.Performing;
                    case NON_PERFORMING ->
                        PerfomanceConfigurationEnum.NonPerforming;
                    case CLOSED ->
                        PerfomanceConfigurationEnum.Closed;
                    case OVERDRAFT ->
                        PerfomanceConfigurationEnum.Overdraft;
                    default ->
                        PerfomanceConfigurationEnum.Unclassified;
                })
                        .collect(Collectors.toList());
    }

    public void loanPerformance(LoanModel loan, LocalDate cobDate) {

        try {

            Optional<LoanRepaymentScheduleModel> oldestLoanScheduleOptional = repaymentScheduleRepository
                    .findOldestUnpaidSchedule(loan.getLoanId());

            // What if oldest schdule does not exist?
            if (oldestLoanScheduleOptional.isPresent()) {

                int dpd = 0;

                LoanRepaymentScheduleModel oldestLoanSchedule = oldestLoanScheduleOptional.get();

                LocalDate performanceClassificationDate = oldestLoanSchedule.getGracePeriod() != null
                        ? oldestLoanSchedule.getGracePeriod()
                        : oldestLoanSchedule.getDueDate();

                if (performanceClassificationDate.isBefore(cobDate)) {
                    dpd = (int) Math.max(ChronoUnit.DAYS.between(performanceClassificationDate, cobDate), 1);
                }

                PerformanceConfigurationModel performanceConfiguration = performanceConfigurationRepository
                        .findLoanPerformanceWhereStartDpdIsLessThanOrEqualAndEndDpdIsGreaterThanOrEqual(dpd);

                log.info("EodActivitiesService | Loan Performance | Loan ID: {} | DPD: {} | Performance Category: {}",
                        loan.getLoanId(), dpd, performanceConfiguration);

                if (performanceConfiguration != null) {
                    loan.setPerformanceCategoryId(performanceConfiguration.getLm_id());
                    loan.setPerformanceCategoryName(performanceConfiguration.getLm_name());
                    loan.setPerformanceCategoryGroup(performanceConfiguration.getLm_performanceClassification());
                    loanRepository.save(loan);
                }

            }
        } catch (Exception ex) {
            log.error("Error processing loan performance classifications", ex);
        }
    }

    public String getUserAndBranchCodeUsingOverDraftApprovedById(OverdraftContractModel overdraftContractModel) {
        try {
            String token = CommonUtil.getCurrentUserToken();
            log.info("Fetching user profile for ApprovedById: {}", overdraftContractModel.getApprovedById());
    
            UserProfileDto[] userProfileDtos = retrieveAllUsersByUserIdsService.fetchAllUsersByUsersIds(
                String.valueOf(overdraftContractModel.getApprovedById()), token
            );

            log.info("User profile | userProfileDtos: {}", userProfileDtos);
    
            if (userProfileDtos == null || userProfileDtos.length == 0) {
                log.info("No user found for ApprovedById: {}", overdraftContractModel.getApprovedById());
                return null;
            }

            for (UserProfileDto userProfile : userProfileDtos) {
                log.info("User found: {} | Branch Code: {}", userProfile.getId(), userProfile.getBranch_code());

                if (userProfile.getBranch_code() != null) {
                    return CommonUtil.extractBranchCode(userProfile.getBranch_code().get(0));
                } else {
                    log.info("Branch code is null for user ID: {}", userProfile.getId());
                }
            }
    
        } catch (Exception e) {
            log.error("Error fetching branch code for ApprovedById: {}", overdraftContractModel.getApprovedById(), e);
        }
        return null;
    }     

    public Optional<String> getAccountNumberFromAccountTable(String accountNo, String branchCode){
        log.info("Account number: {} | Branch code: {}", accountNo, branchCode);
        Optional<String> account = null;
        try {
            account = accountsRepository.findAccountNumberByReplicatedFromAndBranchCode(accountNo, branchCode);
        } catch (Exception e) {
            log.error("Error fetching replicated account number", e);
        }
        log.info("Retrieved replicated account number: {}", account);
        return  account;
    }

    public static Map<String, Object> getComputeDays(ProductResponseDto product) {
        PricingConfiguration cfg = product.getResponseData().getPricingConfiguration();
        String raw = cfg.getIntComputeDays();
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException(String.format(
                    "Invalid pricing configuration '%s' for product %s",
                    raw, product.getResponseData().getId()
            ));
        }

        // first, determine days-per-year
        final int yearDays;
        String computeType = DayCountConvention.ACTUAL_365.name();
        switch (raw) {
            case "Actual/360":
                yearDays = 360;
                computeType =  DayCountConvention.ACTUAL_360.name();
                break;
            case "Actual/365":
                yearDays = 365;
                break;
            case "Actual/Actual":
                yearDays = Year.now().length();
                computeType =  DayCountConvention.ACTUAL_ACTUAL.name();
                break;
            case "30E/360":
                computeType =  DayCountConvention.ACTUAL_30E.name();
                yearDays = 360;
                break;
            default:
                String[] parts = raw.split("/");
                if (parts.length == 2) {
                    try {
                        yearDays = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException e) {
                        log.error("Error parsing '{}' for product {}", raw, product.getResponseData().getId());
                        throw new BadRequestException(String.format(
                                "Invalid pricing configuration '%s' for product %s",
                                raw, product.getResponseData().getId()
                        ));
                    }
                } else {
                    throw new BadRequestException(String.format(
                            "Invalid pricing configuration '%s' for product %s",
                            raw, product.getResponseData().getId()
                    ));
                }
        }

        // then compute days-per-month (integer division)


        return Map.of(
                "year",  yearDays,
                "computeType", computeType
        );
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

    public static boolean isLoanTenorWithinRange(BigDecimal loanValue, LoanTenorPeriod loanPeriod,
                                                  BigDecimal minValue, LoanTenorPeriod minPeriod,
                                                  BigDecimal maxValue, LoanTenorPeriod maxPeriod,
                                                  boolean isActual360) {
        if (usesMixedCalendarAndFixedUnits(loanPeriod, minPeriod, maxPeriod)) {
            LoanTenorPeriod comparisonUnit = getCoarsestTenorPeriod(loanPeriod, minPeriod, maxPeriod);
            BigDecimal comparableLoan = convertTenorValue(loanValue, loanPeriod, comparisonUnit, isActual360, RoundingMode.CEILING);
            BigDecimal comparableMin = convertTenorValue(minValue, minPeriod, comparisonUnit, isActual360, RoundingMode.CEILING);
            BigDecimal comparableMax = convertTenorValue(maxValue, maxPeriod, comparisonUnit, isActual360, RoundingMode.CEILING);

            return comparableLoan.compareTo(comparableMin) >= 0 && comparableLoan.compareTo(comparableMax) <= 0;
        }

        return convertToWeeks(loanValue, loanPeriod, isActual360).compareTo(convertToWeeks(minValue, minPeriod, isActual360)) >= 0
                && convertToWeeks(loanValue, loanPeriod, isActual360).compareTo(convertToWeeks(maxValue, maxPeriod, isActual360)) <= 0;
    }

    private static boolean usesMixedCalendarAndFixedUnits(LoanTenorPeriod... periods) {
        boolean hasCalendarUnit = Arrays.stream(periods).anyMatch(CommonUtil::isCalendarBasedTenorPeriod);
        boolean hasFixedUnit = Arrays.stream(periods).anyMatch(period -> !isCalendarBasedTenorPeriod(period));
        return hasCalendarUnit && hasFixedUnit;
    }

    private static boolean isCalendarBasedTenorPeriod(LoanTenorPeriod period) {
        return period == LoanTenorPeriod.MONTHS || period == LoanTenorPeriod.YEARS;
    }

    private static LoanTenorPeriod getCoarsestTenorPeriod(LoanTenorPeriod... periods) {
        return Arrays.stream(periods)
                .max(Comparator.comparingInt(CommonUtil::getTenorGranularity))
                .orElse(LoanTenorPeriod.DAYS);
    }

    private static int getTenorGranularity(LoanTenorPeriod period) {
        switch (period) {
            case HOURS:
                return 0;
            case DAYS:
                return 1;
            case WEEKS:
                return 2;
            case MONTHS:
                return 3;
            case YEARS:
                return 4;
            default:
                throw new BadRequestException("Invalid duration: " + period);
        }
    }

    private static BigDecimal convertTenorValue(BigDecimal value, LoanTenorPeriod sourcePeriod,
                                                LoanTenorPeriod targetPeriod, boolean isActual360,
                                                RoundingMode roundingMode) {
        if (sourcePeriod == targetPeriod) {
            return value;
        }

        BigDecimal totalDays = convertToDays(value, sourcePeriod, isActual360);
        return convertDaysToTenor(totalDays, targetPeriod, isActual360, roundingMode);
    }

    private static BigDecimal convertToDays(BigDecimal value, LoanTenorPeriod duration, boolean isActual360) {
        switch (duration) {
            case HOURS:
                return value.divide(BigDecimal.valueOf(HOURS_IN_DAY), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
            case DAYS:
                return value;
            case WEEKS:
                return value.multiply(BigDecimal.valueOf(DAYS_IN_WEEK));
            case MONTHS:
                return value.multiply(isActual360 ? BigDecimal.valueOf(DAYS_IN_MONTH) : getActualMonthAverageDays());
            case YEARS:
                return value.multiply(isActual360 ? BigDecimal.valueOf(360) : BigDecimal.valueOf(DAYS_IN_YEAR));
            default:
                throw new BadRequestException("Invalid duration: " + duration);
        }
    }

    private static BigDecimal convertDaysToTenor(BigDecimal totalDays, LoanTenorPeriod targetPeriod,
                                                 boolean isActual360, RoundingMode roundingMode) {
        switch (targetPeriod) {
            case HOURS:
                return totalDays.multiply(BigDecimal.valueOf(HOURS_IN_DAY)).setScale(0, roundingMode);
            case DAYS:
                return totalDays.setScale(0, roundingMode);
            case WEEKS:
                return totalDays.divide(BigDecimal.valueOf(DAYS_IN_WEEK), 0, roundingMode);
            case MONTHS:
                return totalDays.divide(isActual360 ? BigDecimal.valueOf(DAYS_IN_MONTH) : getActualMonthAverageDays(), 0, roundingMode);
            case YEARS:
                return totalDays.divide(isActual360 ? BigDecimal.valueOf(360) : BigDecimal.valueOf(DAYS_IN_YEAR), 0, roundingMode);
            default:
                throw new BadRequestException("Invalid duration: " + targetPeriod);
        }
    }

    public static BigDecimal getActualMonthAverageDays() {
        return BigDecimal.valueOf(DAYS_IN_YEAR).divide(BigDecimal.valueOf(MONTHS_IN_YEAR), 2, RoundingMode.HALF_UP); // ≈ 30.4167
    }


    public   void checkAndUpdateLoanLoanEffectiveDate(LoanModel loanDetails, LocalDate businessDate) {
        if (loanDetails.getInterestValueScheduledDate() == null
                && !loanDetails.getInterestValueEffectiveDate().equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)
                && loanDetails.getInterestValueEffectiveDate().equals(InterestValueEffectiveDateEnum.ON_APPROVAL)

        ) {
            loanDetails.setInterestValueScheduledDate(Timestamp.valueOf(businessDate.atStartOfDay()));
        }
    }

    public static String sanitizeEmail(Object input) {
        if (input == null) return null;

        String email;

        if (input instanceof String) {
            email = (String) input;
        } else if (input instanceof String[] array && array.length > 0) {
            email = array[0];
        } else if (input instanceof java.util.List<?> list && !list.isEmpty()) {
            Object first = list.get(0);
            email = (first instanceof String) ? (String) first : null;
        } else {
            return null;
        }

        if (email == null || email.trim().isEmpty()) return null;

        email = email.trim();
        if (email.equalsIgnoreCase("null") || email.equalsIgnoreCase("[]")) return null;

        return email;
    }

    public LoanDto toLoanDto(LoanDraftDto draftDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(draftDto, LoanDto.class);
    }

    public void validateEquityContribution(ProductResponseDto product, LoanDto loan, LoanRequestModel loanRequestModel){
        if (product == null || product.getResponseData() == null ||
                product.getResponseData().getProductEligibilityCriteria() == null) {
            return;
        }
        var eligibilityCriteria = product.getResponseData().getProductEligibilityCriteria();
        if (!eligibilityCriteria.isRequireEquityContrib()) {
            return;
        }
        if (loan.getEquityContribution() != null && loan.getEquityContribution().compareTo(BigInteger.ZERO) <= 0) {
            log.info("Equity contribution percentage sent from request: {}", loan.getEquityContribution());
            throw new BadRequestException("Equity contribution cannot be null or 0 for this product");
        }

        String equityContribType = eligibilityCriteria.getEquityContribType();
        assert loan.getEquityContribution() != null;
        BigDecimal equityContribution = new BigDecimal(loan.getEquityContribution());

        if (RANGE.equalsIgnoreCase(equityContribType)) {
            log.info("Range Equity Contribution Type.");
            validateRangeEquityContribution(equityContribution, eligibilityCriteria);
        } else if (FIXED.equalsIgnoreCase(equityContribType)) {
            log.info("Fixed Equity Contribution Type.");
            validateFixedEquityContribution(equityContribution, eligibilityCriteria);
        } else {
            log.warn("Unknown equity contribution type: {}", equityContribType);
        }

        calculatePrincipalAfterEquityDeduction(loan, loanRequestModel, equityContribution);
        loanRequestModel.setEquityContribution(loan.getEquityContribution());
        loanRequestModel.setEquityContributionRequired(true);
    }

    /**
     * Validates equity contribution for range type
     */
    private static void validateRangeEquityContribution(BigDecimal equityContribution,
                                                        ProductEligibilityCriteriaDto eligibilityCriteria) {
        BigDecimal minValue = eligibilityCriteria.getContributionValueFrom();
        BigDecimal maxValue = eligibilityCriteria.getContributionValueTo();

        log.info("Contribution value from : {} :: Contribution value to :{}", minValue, maxValue);
        if (equityContribution.compareTo(minValue) < 0 ||
                equityContribution.compareTo(maxValue) > 0) {
            log.info("Equity contribution must be between {} and {} for this product", minValue, maxValue);
            throw new BadRequestException(
                    String.format("Equity contribution must be between %.2f and %.2f percent for this product",
                            minValue, maxValue)
            );
        }
    }

    /**
     * Validates equity contribution for fixed type
     */
    private static void validateFixedEquityContribution(BigDecimal equityContribution,
                                                        ProductEligibilityCriteriaDto eligibilityCriteria) {
        log.info("Contribution value: {}", eligibilityCriteria.getContributionValueFrom());
        if (eligibilityCriteria.getContributionValueFrom() != null &&
                equityContribution.compareTo(eligibilityCriteria.getContributionValueFrom()) != 0) {
            log.info("Equity contribution must be exactly {} for this product",eligibilityCriteria.getContributionValueFrom() );
            throw new BadRequestException(
                    String.format("Equity contribution must be exactly %.2f for this product", eligibilityCriteria.getContributionValueFrom())
            );
        }
    }

    /**
     * Calculates the principal amount after equity contribution deduction
     */
    private static void calculatePrincipalAfterEquityDeduction(LoanDto loan, LoanRequestModel loanRequestModel, BigDecimal equityPercentage) {
        BigDecimal originalPrincipal = loan.getPrincipal();

        // Store original principal before equity deduction
        loanRequestModel.setPrincipalBeforeEquity(originalPrincipal);

        // Calculate equity deduction amount: (original principal * equity percentage) / 100
        BigDecimal equityDeduction = originalPrincipal
                .multiply(equityPercentage)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        // Calculate new principal: original principal - equity deduction
        BigDecimal newPrincipal = originalPrincipal.subtract(equityDeduction);

        log.info("Original Principal: {}, Equity Percentage: {}%, Equity Deduction: {}, New Principal: {}",
                originalPrincipal, equityPercentage, equityDeduction, newPrincipal);

        loanRequestModel.setPrincipal(newPrincipal);
        loanRequestModel.setPreviousPrincipal(newPrincipal);
    }

    public static String totalAmountFormat(BigDecimal amount) {
        if (amount == null) return "0.00";
        NumberFormat formatter = NumberFormat.getNumberInstance(Locale.US);
        formatter.setMinimumFractionDigits(2);
        formatter.setMaximumFractionDigits(2);

        return formatter.format(amount);
    }

    public static LocalDate businessDate(CamsService camsService){
        EocDateChangeResponse.Value businessData = camsService.eocDate();
        if (businessData == null || businessData.getDate() == null) {
            throw new BadRequestException("Error retrieving business date");
        }
        log.info("Business Date: {}", businessData.getDate());
        return LocalDate.parse(businessData.getDate());
    }

    public static void validateChargeTaxes(List<ChargeRequestDto> chargeRequestList,
                                           String productCode) {
        if (chargeRequestList == null || chargeRequestList.isEmpty()) {
            return;
        }

        for (ChargeRequestDto charge : chargeRequestList) {
            List<ChargeApplicableTaxWrapperDto> wrapperList = charge.getChargeApplicableTaxArray();
            // If no tax wrapper provided, skip this charge
            if (wrapperList == null || wrapperList.isEmpty()) {
                continue;
            }

            for (ChargeApplicableTaxWrapperDto wrapper : wrapperList) {
                List<ChargeApplicableTaxDto> taxes = wrapper.getChargeApplicableTaxes();

                // If a wrapper is present, it MUST contain at least 1 tax
                if (taxes == null || taxes.isEmpty()) {
                    throw new BadRequestException(
                            "Invalid tax configuration for charge '" + charge.getName()
                                    + "'. 'charge_applicable_taxes' cannot be empty when 'charge_applicable_tax' is supplied." +
                            "for product code: " + productCode);
                }

                for (ChargeApplicableTaxDto taxDto : taxes) {
                    if (taxDto == null
                            || taxDto.getTaxId() == null
                            || taxDto.getTaxName() == null
                            || taxDto.getTaxName().trim().isEmpty()) {

                        throw new BadRequestException(
                                "Invalid tax configuration for charge '" + charge.getName()
                                        + "'. Each entry in 'charge_applicable_taxes' must contain non-null 'tax_id' and 'tax_name'." +
                                        "for product code: " + productCode);
                    }
                }
            }
        }
    }

    public static BigDecimal safeDecimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * Resolves the branch code with a safe default fallback.
     * Returns "HQ" if the provided branch code is null or empty.
     * 
     * @param branchCode The branch code to validate
     * @return The branch code if valid, otherwise "HQ"
     */
    public static String resolveBranchCodeWithDefault(String branchCode) {
        return (branchCode != null && !branchCode.trim().isEmpty()) ? branchCode : "HQ";
    }

    /**
     * Resolves the branch code for an account with proper fallback handling.
     * Attempts to fetch the branch code from the account table, with multiple fallback levels:
     * 1. Fetches from account table using the account number and branch code
     * 2. Falls back to the branch code from account value if fetch fails
     * 3. Defaults to "HQ" if branch code is null or empty
     * 
     * @param accountNumber The account number
     * @param accountValue The account value containing branch information
     * @param commonUtil Instance of CommonUtil for account table lookup
     * @param loggerUtil Logger instance for logging (can be LoggerUtil or org.slf4j.Logger)
     * @return The resolved branch code, defaults to "HQ" if not found
     */
    public static String resolveBranchCodeFromAccount(
            String accountNumber, 
            AccountRetrieverResponseDto.AccountValue accountValue,
            CommonUtil commonUtil,
            Object loggerUtil) {
        
        String branchCode = accountValue != null ? accountValue.getBranchCode() : null;
        
        // Return default if branch code is null or empty
        if (branchCode == null || branchCode.trim().isEmpty()) {
            logWarn(loggerUtil, "Branch code is null or empty for Account No: {}. Defaulting to 'HQ'", accountNumber);
            return "HQ";
        }
        
        // Try to fetch from account table, fallback to account value on error
        try {
            Optional<String> resolvedBranch = commonUtil.getAccountNumberFromAccountTable(accountNumber, branchCode);
            String result = resolvedBranch.orElse(branchCode);
            logInfo(loggerUtil, "Branch code resolved for Account No {}: {}", accountNumber, result);
            return result;
        } catch (Exception e) {
            logWarn(loggerUtil, "Error fetching branch code from account table for Account No {}: {}. Using branch code from account value: {}", 
                    accountNumber, e.getMessage(), branchCode);
            return branchCode;
        }
    }

    /**
     * Helper method to log info messages with different logger types
     */
    private static void logInfo(Object logger, String message, Object... args) {
        if (logger instanceof LoggerUtil) {
            ((LoggerUtil) logger).info(message, args);
        } else if (logger instanceof org.slf4j.Logger) {
            ((org.slf4j.Logger) logger).info(message, args);
        }
    }

    /**
     * Helper method to log warn messages with different logger types
     */
    private static void logWarn(Object logger, String message, Object... args) {
        if (logger instanceof LoggerUtil) {
            ((LoggerUtil) logger).warn(message, args);
        } else if (logger instanceof org.slf4j.Logger) {
            ((org.slf4j.Logger) logger).warn(message, args);
        }
    }

    public boolean isInternalAccount(String accountNo, DisbursementAccountSourceEnum disbursementAccountSource) {
        if (DisbursementAccountSourceEnum.SUSPENSE_ACCOUNT.equals(disbursementAccountSource)) {
            return true;
        }
        String accessToken = getCurrentUserToken();
        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                .fetchAccountDetails(accountNo, accessToken);
        if (accountDetails.getBody() == null || accountDetails.getBody().getValue() == null) {
            throw new BadRequestException("Unable to retrieve account details for account: " + accountNo);
        }
        String accountCustomerId = accountDetails.getBody().getValue().getCustomerId();
        return "internal".equalsIgnoreCase(accountCustomerId);
    }

}
