package co.peerless.seabaas.services;

import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.charge.ChargeDetailRetriever;
import co.peerless.seabaas.client.journal.JournalTransactionReversalClient;
import co.peerless.seabaas.client.journal.TransactionJournalCreatorClient;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.tax.TaxDetailRetriever;
import co.peerless.seabaas.client.transactions.AccountTransactionsRetriever;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.AccountingEntryDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.ChargeValue;
import co.peerless.seabaas.dto.ChargesTaxesPenaltyDto;
import co.peerless.seabaas.dto.LoanDetailDto;
import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.ChargeApplicableTaxDto;
import co.peerless.seabaas.dto.request.ImpactedLedgerDto;
import co.peerless.seabaas.dto.request.JournalTransactionReversalDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.ChargeAndTaxResponse;
import co.peerless.seabaas.dto.response.ChargeResponseBodyDto;
import co.peerless.seabaas.dto.response.ChargeResponseDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.dto.response.TaxResponseBodyDto;
import co.peerless.seabaas.dto.response.TransactionResponseBodyDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.ChargeAndTaxApplicableType;
import co.peerless.seabaas.enums.ChargeType;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.TrancheRepaymentStrategy;
import co.peerless.seabaas.enums.TranchMethodEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.exceptions.UnProcessableEntityException;
import co.peerless.seabaas.model.lms.ChargeAndTaxModel;
import co.peerless.seabaas.model.lms.ChargeModel;
import co.peerless.seabaas.model.lms.EquityContributionModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanRestructuring;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.repository.lms.AdditionalFacilityDetailsRepo;
import co.peerless.seabaas.repository.lms.ChargeModelRepository;
import co.peerless.seabaas.repository.lms.ChargesAndTaxesRepository;
import co.peerless.seabaas.repository.lms.ConsumedPortfolioRepo;
import co.peerless.seabaas.repository.lms.EquityContributionRepository;
import co.peerless.seabaas.repository.lms.LoanAssetRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanRestructuringRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static co.peerless.seabaas.util.CommonUtil.DECIMAL_RESOLUTION;
import static co.peerless.seabaas.util.CommonUtil.extractAccountLedger;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserProfile;
import static co.peerless.seabaas.util.CommonUtil.prependBearerToAccessToken;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.CommonUtil.updateConsumedPortfolioLimit;
import static co.peerless.seabaas.util.Constants.COMPARE_CHARGE_TYPE;
import static co.peerless.seabaas.util.Constants.COMPARE_TAX_TYPE;
import static co.peerless.seabaas.util.Constants.FIXED_CHARGE_TYPE;
import static co.peerless.seabaas.util.Constants.FIXED_TAX_TYPE;
import static co.peerless.seabaas.util.Constants.LARGEST_OF_COMPARE_PARAMETER;
import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static co.peerless.seabaas.util.Constants.VARIABLE_CHARGE_TYPE;
import static co.peerless.seabaas.util.Constants.VARIABLE_TAX_TYPE;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

/**
 * Service class responsible for handling loan disbursements.
 * <p>
 * This service is responsible for processing the disbursement of loan amounts to borrowers.
 * It ensures that the necessary checks are performed before releasing funds, such as verifying
 * the loan approval, calculating the disbursed amount, and updating relevant records. The service
 * also involve interacting with financial systems to facilitate the actual transfer of funds.
 * </p>
 **/
@Service
@Slf4j
@RequiredArgsConstructor
public class LoanDisbursementService {

    @Value("${spring.cloud.openfeign.client.config.transaction-journal-api.defaultRequestHeaders.callerName}")
    private String journalPostingCallerName;

    @Value("${spring.cloud.openfeign.client.config.transaction-journal-api.defaultRequestHeaders.callerid}")
    private String journalPostingCallerId;

    @Value("${debit-customer-account-for-tax}")
    private boolean debitCustomerAccountForTax;

    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final LoanTranchRepository loanTranchRepository;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final TransactionJournalCreatorClient transactionJournalCreatorClient;
    private final ObjectMapper objectMapper;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final TaxDetailRetriever taxDetailRetriever;
    private final ChargesAndTaxesRepository chargesAndTaxesRepository;
    private final EquityContributionRepository equityContributionRepository;
    private final JournalTransactionReversalClient journalTransactionReversalClient;
    private final LoanRepaymentScheduleServiceV1 loanRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EmailNotificationService emailNotificationService;
    private final InAppNotificationService inAppNotificationService;
    private final ChargeService chargeService;
    private final ChargeModelRepository chargeModelRepository;
    private final AccountRetrieverClient accountRetrieverClient;
    private final LoanAssetRepository loanAssetRepository;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    private final AccountTransactionsRetriever accountTransactionsRetriever;
    private final ModelMapper modelMapper;
    private final CommonUtil commonUtil;
    private final ConsumedPortfolioRepo consumedPortfolioRepo;
    private final CamsService camsService;

//    @Autowired
//    private LoggerUtil log;

    public void disburseLoanToCustomer(LoanRequestModel loanRequest, Collection<LoanTranchModel> tranches, Map<String, String> loanMap,
                                       AuditMetaInfoDto auditMetaInfoDto) {

        EocDateChangeResponse.Value businessData = camsService.eocDate();
        if (businessData == null || businessData.getDate() == null) {
            throw new BadRequestException("Error retrieving business date");
        }
        LocalDate businessDate = LocalDate.parse(businessData.getDate());


        AccountEventEnum eventName = AccountEventEnum.Disbursement;
        log.info("loanRequest ========  id {}", loanRequest.getRequestId());
        Collection<LoanTranchModel> updatedTranchModels = new HashSet<>();
        List<TransactionJournalDto.CreditEntries> principleDisbursementCreditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> principleDisbursementDebitEntries =  new ArrayList<>();
        List<TransactionJournalDto.CreditEntries> chargeCreditEntries =  new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> chargeDebitEntries = new ArrayList<>();


        List<TransactionJournalDto.CreditEntries> taxCreditEntries =  new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> taxDebitEntries = new ArrayList<>();

        Collection<ChargeAndTaxModel> chargeAndTaxModels = new HashSet<>();
        Collection<EquityContributionModel> equityContributionModels = new HashSet<>();;

        List<String> successfulJournalTransactionIds = new LinkedList<>();
        boolean isEquityContributionSufficientlyFunded = false;
        BigDecimal approvedPrincipleAmount = loanRequest.getPrincipal();
        String disbursementType = (loanRequest.isTranchedDisbursementEnabled() ? "Tranch Disbursement" : "Principal Disbursement");
        try {

            if (loanRequest.isCreditLine()) {
                persistLoanUpdates(loanRequest, tranches,
                        loanMap, auditMetaInfoDto, updatedTranchModels, null,
                        null, equityContributionModels, chargeAndTaxModels, businessDate);
            }
            else if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                    (tranches == null || tranches.isEmpty())) {
                log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer |  No tranches to disburse found on this tranched loan request [{}]. " +
                        "Updating the loan's Status & ApplicationStage to 'APPROVED'", loanRequest.getRequestId());
                updateLoanRequestAndCreateLoanRecord(loanRequest, tranches, auditMetaInfoDto, loanMap, businessDate);
                return;
            } else {
                log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer |  initiating tranches loanRequest disbursement for loanRequest id [{}] ", loanRequest.getLoanId());

                JournalResponseStatus journalStatusResponse;
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanRequest.getProductId());

                LoanDto loanDto = modelMapper.map(loanRequest, LoanDto.class);
//                boolean isValidationSuccess = commonUtil.validatePortfolioLimit(productResponseDto, loanDto, true);
                boolean isValidationSuccess = commonUtil.validatePortfolio(productResponseDto, loanDto, true);

                if (!isValidationSuccess) {
                    throw new BadRequestException("The booked loans exceed the portfolio limit. Please try with smaller principal amounts.");
                }

                LoanDetailDto loanDetailDto = LoanDetailDto.builder()
                        .loanContractAccount(loanRequest.getLoanAccount())
                        .createdBy(loanRequest.getCreatedBy())
                        .createdById(loanRequest.getCreatedById())
                        .disbursementAcct(loanRequest.getDisburseAcct())
                        .loanProductName(loanRequest.getProductName())
                        .isDisbursementToOtherAccount(isDisbursementToOtherCustomerAccount(loanRequest))
                        .otherCustomerAccount(loanRequest.getOtherAcctNo())
                        .isRequest(true)
                        .isApplyDefaultProductFees(loanRequest.isApplyDefaultProductFees())
                        .primaryAccount(loanRequest.getAcctNo())
                        .loanAccount(loanRequest.getLoanAccount())
                        .isTranchEnabled(loanRequest.isTranchedDisbursementEnabled())
                        .initiatorBranch(loanRequest.getInitiatorBranch())
                        .reviewedBy(loanRequest.getReviewedBy())
                        .reviewerBranch(loanRequest.getReviewerBranch())
                        .id(loanRequest.getRequestId())
                        .build();

                log.info("loanDetailDto ========  {} {}", objectMapper.writeValueAsString(loanDetailDto), loanRequest.getLoanId());

                if ((LoanRequestType.RESTRUCTURING.equals(loanRequest.getLoanRequestType()) ||
                        LoanRequestType.MODIFICATION.equals(loanRequest.getLoanRequestType()))
                        && loanRequest.getDisburseAmount() != null) {
                    approvedPrincipleAmount = loanRequest.getDisburseAmount();
                }

//                if (loanRequest.getStatus() != null && loanRequest.getStatus().equals(LoanStatus.APPROVED) && productResponseDto != null && productResponseDto.getResponseData() != null && productResponseDto.getResponseData().getProductEligibilityCriteria() != null
//                        && productResponseDto.getResponseData().getProductEligibilityCriteria().isRequireEquityContrib()) {
//                    loanRequest.setEquityContributionRequired(true);
//                    isEquityContributionSufficientlyFunded = isEquityContributionFunded(loanRequest);
//                }

                List<ChargeResponseDto> persistedChargesForRequest =
                        loanRequest.isTranchedDisbursementEnabled()
                                ? chargeService.getAllChargesByLoanIdOrRequestId(loanRequest.getRequestId())
                                : new ArrayList<>();

                if (DisbursementMethodEnum.TRANCHE_DISBURSEMENT.equals(loanRequest.getDisburseMethod())) {
                    UserProfileDto reviewer = getCurrentUserProfile();
                    LocalDateTime modifiedAt = LocalDateTime.now();
                    tranches.forEach(tranche -> {
                        if (tranche != null && !DisbursementStatusEnum.DISBURSED.equals(tranche.getDisbursementStatus())) {
                            tranche.setTranchStatus(LoanStatus.APPROVED);
                            tranche.setReviewedBy(reviewer.getUsername());
                            tranche.setReviewedById(reviewer.getId());
                            tranche.setReviewedDate(Timestamp.valueOf(businessDate.atStartOfDay()));
                            tranche.setLastModifiedBy(reviewer.getUsername());
                            tranche.setLastModifiedById(reviewer.getId());
                            tranche.setLastModifiedDate(modifiedAt);
                            if (tranche.getDisbursementStatus() == null) {
                                tranche.setDisbursementStatus(DisbursementStatusEnum.PENDING);
                            }
                        }
                    });
                }

                BigDecimal finalApprovedPrincipleAmount = approvedPrincipleAmount;
                tranches.stream()
                        .filter(tranchRequest -> (loanRequest.getStatus().equals(LoanStatus.APPROVED) || loanRequest.getStatus().equals(LoanStatus.DISBURSED) || LoanStatus.APPROVED.equals(tranchRequest.getTranchStatus())) && DisbursementStatusEnum.PENDING.equals(tranchRequest.getDisbursementStatus()))
                        .filter(tranchRequest -> isEligibleForDisbursement(loanRequest, tranchRequest, businessDate))
                        .forEach(tranchRequest -> {

                            String recipientAccountNumber = "";
                            assert Objects.requireNonNull(productResponseDto).getResponseData() != null;
                            try {
                                log.info("Product Response data: {}", objectMapper.writeValueAsString(productResponseDto.getResponseData()));
                            } catch (JsonProcessingException e) {
                                throw new RuntimeException(e);
                            }
                            Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.DefaultDisbursementAccount);
                            if (accountingEntryOptional.isPresent()) {
                                //CreditAccount is defaultDisbursementAccount from product object
                                AccountingEntryDto accountingEntry = accountingEntryOptional.get();
                                try {
                                    log.info("Default Disbursement Accounting entry, {}", objectMapper.writeValueAsString(accountingEntry));
                                } catch (JsonProcessingException e) {
                                    throw new RuntimeException(e);
                                }
                                recipientAccountNumber = accountingEntry.getAccountingEntryLedgers().stream()
                                        .filter(ledger -> ledger.getType() != null && ledger.getType().equalsIgnoreCase("credit"))
                                        .map(AccountingEntryDto.Ledger::getAccountNumber)
                                        .findFirst()
                                        .orElse(null);
                            }
                            log.info("Recipient Account Number before null check: {}", recipientAccountNumber);
                            if (recipientAccountNumber == null || recipientAccountNumber.isEmpty()) {
                                recipientAccountNumber = loanDetailDto.getIsDisbursementToOtherAccount() ? loanRequest.getOtherAcctNo() : loanRequest.getDisburseAcct();
                                log.info("Recipient Account Number used finally: {}", recipientAccountNumber);
                            }


                            TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                                    .creditAmount(roundBigDecimalAmount(tranchRequest.getAmount()))
                                    .creditAccountNumber(recipientAccountNumber)
                                    .creditNarration(String.format("%s - Loan: %s - Loan Ref: %s ", disbursementType, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                                    .build();

                            TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                                    .debitAmount(roundBigDecimalAmount(tranchRequest.getAmount()))
                                    .debitAccountNumber(loanRequest.getLoanAccount())
                                    .debitNarration(String.format("%s - Loan: %s - Loan Ref: %s ", disbursementType, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                                    .build();

                            principleDisbursementCreditEntries.add(creditEntry);
                            principleDisbursementDebitEntries.add(debitEntry);

                            auditMetaInfoDto.setDebitAccountLedgers(loanRequest.getLoanAccount());
                            auditMetaInfoDto.setCreditAccountLedgers(recipientAccountNumber);

                            tranchRequest.setCreatedById(loanDetailDto.getCreatedById());
                            tranchRequest.setCreatedBy("Loan Disbursement");
                            tranchRequest.setDateCreated(LocalDateTime.now());
                            updatedTranchModels.add(tranchRequest);

                            // Ensures that fees & taxes that apply at loan disbursement stage, are only applied once - during the initial disbursement of funds into customer's account.
//                            if (tranchRequest.getTranchId() == 1) {
//                                // calculate and apply upfront charge deductions on loanRequest
//                                applyUpfrontChargeDeductionsOnLoanDisbursed(loanDetailDto, tranchRequest, finalApprovedPrincipleAmount, productResponseDto, eventName, chargeCreditEntries, chargeDebitEntries, taxCreditEntries, taxDebitEntries, chargeAndTaxModels, recipientAccountNumber);
//                                // calculate and apply upfront tax deductions on loanRequest
//                                applyUpfrontTaxDeductionsOnLoanDisbursed(loanDetailDto, tranchRequest, finalApprovedPrincipleAmount, productResponseDto, eventName, taxCreditEntries, taxDebitEntries, chargeAndTaxModels, chargeCreditEntries);
//                            }

                            if(loanRequest.isTranchedDisbursementEnabled()){
                                applyAllocatedChargeAndTaxFromSnapshot(loanRequest, tranchRequest, recipientAccountNumber,
                                        persistedChargesForRequest,
                                        chargeCreditEntries,
                                        chargeDebitEntries,
                                        taxCreditEntries,
                                        taxDebitEntries,
                                        chargeAndTaxModels
                                );
                            }else{
                                // preserve existing behaviour for non-tranched loans
                                applyUpfrontChargeDeductionsOnLoanDisbursed(
                                        loanDetailDto,
                                        tranchRequest,
                                        finalApprovedPrincipleAmount,
                                        productResponseDto,
                                        eventName,
                                        chargeCreditEntries,
                                        chargeDebitEntries,
                                        taxCreditEntries,
                                        taxDebitEntries,
                                        chargeAndTaxModels,
                                        recipientAccountNumber
                                );

                                applyUpfrontTaxDeductionsOnLoanDisbursed(
                                        loanDetailDto,
                                        tranchRequest,
                                        finalApprovedPrincipleAmount,
                                        productResponseDto,
                                        eventName,
                                        taxCreditEntries,
                                        taxDebitEntries,
                                        chargeAndTaxModels,
                                        chargeCreditEntries
                                );
                            }


                        });

                if (!updatedTranchModels.isEmpty()) {

                    String txnValueDate = String.valueOf(businessDate);

//                    if(InterestValueEffectiveDateEnum.SCHEDULED_DATE.equals(loanRequest.getInterestValueEffectiveDate()) &&
//                            loanRequest.getInterestValueScheduledDate() != null) {
//                        txnValueDate = getUTCDateTimeStamp(loanRequest.getInterestValueScheduledDate());
//                    }

                    TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                            .requestId(UUID.randomUUID().toString())
                            .initiatedBy(loanRequest.getCreatedBy())
                            .approvedBy(loanRequest.getReviewedBy())
                            .transactionCategory(TRANSACTION_CATEGORY)
                            .transactionSource(TRANSACTION_SOURCE)
                            .transactionSubSource(loanRequest.getTransactionSubSource())
                            .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                            .approvedByBranchCode(loanRequest.getReviewerBranch())
                            .thirdPartySource(SYSTEM_NAME)
                            .initiatedDate(getUTCDateTimeStamp())
                            .currencyCode(loanRequest.getCurrency())
                            .approvedDate(getUTCDateTimeStamp())
                            .valueDate(txnValueDate)
                            .loanContractId(loanRequest.getLoanAccount())
                            .isFuture(false)
                            .isCrossCurrency(false)
                            .creditEntries(principleDisbursementCreditEntries)
                            .debitEntries(principleDisbursementDebitEntries)
                            .daoCode(loanRequest.getRelationshipOfficerCode())
                            .build();
                    String customerJournalRequestString = objectMapper.writeValueAsString(transactionJournalDto);
                    journalStatusResponse = postJournalEntry(transactionJournalDto);
                    successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
                    if (journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
                        if (!chargeCreditEntries.isEmpty() && !chargeDebitEntries.isEmpty()) {
                            transactionJournalDto = TransactionJournalDto.builder()
                                    .requestId(UUID.randomUUID().toString())
                                    .initiatedBy(loanRequest.getCreatedBy())
                                    .approvedBy(loanRequest.getReviewedBy())
                                    .transactionCategory(TRANSACTION_CATEGORY)
                                    .transactionSource(TRANSACTION_SOURCE)
                                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                                    .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                                    .approvedByBranchCode(loanRequest.getReviewerBranch())
                                    .thirdPartySource(SYSTEM_NAME)
                                    .initiatedDate(getUTCDateTimeStamp())
                                    .currencyCode(loanRequest.getCurrency())
                                    .approvedDate(getUTCDateTimeStamp())
                                    .valueDate(txnValueDate)
                                    .loanContractId(loanRequest.getLoanAccount())
                                    .isFuture(false)
                                    .isCrossCurrency(false)
                                    .creditEntries(chargeCreditEntries)
                                    .debitEntries(chargeDebitEntries)
                                    .daoCode(loanRequest.getRelationshipOfficerCode())
                                    .build();

                            journalStatusResponse = postJournalEntry(transactionJournalDto);
                            if(journalStatusResponse.is_posting_success() && !journalStatusResponse.getTransactionId().isBlank()) {
                                // send fee notice notification
                                emailNotificationService.sendAnnualFeeChargeNotification(loanRequest, chargeAndTaxModels, businessDate);
                            }
                            successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
                        }
                        if (!taxCreditEntries.isEmpty() && !taxDebitEntries.isEmpty() &&  journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
                            transactionJournalDto = TransactionJournalDto.builder()
                                    .requestId(UUID.randomUUID().toString())
                                    .initiatedBy(loanRequest.getCreatedBy())
                                    .approvedBy(loanRequest.getReviewedBy())
                                    .transactionCategory(TRANSACTION_CATEGORY)
                                    .transactionSource(TRANSACTION_SOURCE)
                                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                                    .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                                    .approvedByBranchCode(loanRequest.getReviewerBranch())
                                    .thirdPartySource(SYSTEM_NAME)
                                    .initiatedDate(getUTCDateTimeStamp())
                                    .currencyCode(loanRequest.getCurrency())
                                    .approvedDate(getUTCDateTimeStamp())
                                    .valueDate(txnValueDate)
                                    .loanContractId(loanRequest.getLoanAccount())
                                    .isFuture(false)
                                    .isCrossCurrency(false)
                                    .creditEntries(taxCreditEntries)
                                    .debitEntries(taxDebitEntries)
                                    .daoCode(loanRequest.getRelationshipOfficerCode())
                                    .build();
                            journalStatusResponse = postJournalEntry(transactionJournalDto);
                            successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
                        }

                        //sb: logic to disburse loan that has equity contribution.
//                        if (isEquityContributionSufficientlyFunded
//                                && loanRequest.isEquityContributionRequired() && (loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER) ||
//                                loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.SUSPENSE_ACCOUNT))) {
//                            log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer | TRANSFER THE PRINCIPAL LOAN AMOUNT TO CUSTOMER'S OTHER ACCOUNT");
//                            journalStatusResponse = transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(loanRequest, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, equityContributionModels);
//                            successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
//                        }

                        if (journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
                            try {
                                persistLoanUpdates(loanRequest, tranches,
                                        loanMap, auditMetaInfoDto, updatedTranchModels, journalStatusResponse,
                                        customerJournalRequestString, equityContributionModels, chargeAndTaxModels, businessDate);
                            } catch (Exception exception) {
                                log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | Exception occurred while persisting loan disbursements update into the database | Exception details: {}",
                                        exception.getLocalizedMessage());
                                int index = 0;
                                if (successfulJournalTransactionIds != null && successfulJournalTransactionIds.size() > 0) {
                                    while (index < successfulJournalTransactionIds.size()) {
                                        journalReversal(successfulJournalTransactionIds.get(index));
                                        index++;
                                    }
                                }
                                updateConsumedPortfolioLimit(modelMapper.map(loanRequest,LoanDto.class), consumedPortfolioRepo);
                                throw new InternalErrorException(exception.getMessage());
                            }
                        } else {
                            if (!loanRequest.isPlacement()) {
//                                loanRequest.setLoanAccount(null);
                            }
                            loanRequestRepository.save(loanRequest);
                            log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | Disbursement Failed. Journal posting could not be completed: error: {} ",
                                    journalStatusResponse.getError_message());
                            throw new InternalErrorException("Disbursement Failed. Journal posting could not be completed: error: " + journalStatusResponse.getError_message());
                        }
                    }
                }
            }
        } catch (Exception exception) {
            int index = 0;
            if (successfulJournalTransactionIds != null && successfulJournalTransactionIds.size() > 0) {
                while (index < successfulJournalTransactionIds.size()) {
                    journalReversal(successfulJournalTransactionIds.get(index));
                    index++;
                }
            }
            if (!loanRequest.isPlacement()) {
//                loanRequest.setLoanAccount(null);
            }
            loanRequestRepository.save(loanRequest);
            log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | loanRequest disbursement error: ", exception);
            throw new InternalErrorException(exception.getMessage());
        }
    }

    @Transactional
    public void persistLoanUpdates(LoanRequestModel loanRequest, Collection<LoanTranchModel> loanDisbursements,
                                   Map<String, String> loanMap,
                                   AuditMetaInfoDto auditMetaInfoDto,
                                   Collection<LoanTranchModel> updatedLoanDisbursementModels, JournalResponseStatus journalStatusResponse, String customerJournalRequestString,
                                   Collection<EquityContributionModel> equityContributionModels, Collection<ChargeAndTaxModel> chargeAndTaxModels,
                                   LocalDate businessDate) {
        UserProfileDto userProfile = getCurrentUserProfile();
        UUID loanId = loanRequest.getLoanId();
        LoanModel updatedLoanModel = new LoanModel();
        BeanUtils.copyProperties(loanRequest, updatedLoanModel);

        try {
            if (LoanRequestType.TRANCH_ADDITION.equals(loanRequest.getLoanRequestType())) {
                Collection<LoanTranchModel> tranchModels = loanTranchRepository.saveAll(loanRequest.getTranches());
                loanRequest.setTranches(loanTranchRepository.saveAll(tranchModels));
                loanRequestRepository.save(loanRequest);
                updateChargesWithLoanId(loanRequest.getRequestId(), loanId);
            } else if (loanRequest.getLoanId() == null) {
                LoanModel loanModel = new LoanModel();
                BeanUtils.copyProperties(loanRequest, loanModel);
                Timestamp trancheEffectiveDate = resolveTrancheEffectiveDate(loanRequest, null);
                if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                        (updatedLoanDisbursementModels == null || updatedLoanDisbursementModels.isEmpty()) || loanRequest.isCreditLine()) {
                    loanModel.setStatus(LoanStatus.APPROVED);
                    loanModel.setApplicationStage(LoanActivityState.APPROVED);
                } else {
                    loanModel.setStatus(LoanStatus.DISBURSED);
                    loanModel.setApplicationStage(LoanActivityState.PERFORMING);
                    if (trancheEffectiveDate != null) {
                        loanModel.setInterestValueScheduledDate(trancheEffectiveDate);
                    } else {
                        commonUtil.checkAndUpdateLoanLoanEffectiveDate(loanModel, businessDate);
                    }
                    if (loanRequest.getDisburseDate() == null) {
                        if (trancheEffectiveDate != null) {
                            loanModel.setDisburseDate(trancheEffectiveDate);
                        } else {
                            loanModel.setDisburseDate(Timestamp.valueOf(businessDate.atStartOfDay()));
                        }
                    }
                    if(loanRequest.getPreviousPrincipal() != null){
                        loanModel.setPreviousPrincipal(loanRequest.getPreviousPrincipal());
                    }
                    if(loanRequest.getPrincipalBeforeEquity() != null){
                        loanModel.setPrincipalBeforeEquity(loanRequest.getPrincipalBeforeEquity());
                    }
                }
                loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
                loanModel.setIsLoanRecord(true);
                loanModel.setIsLoanRequest(false);
                updatedLoanModel = loanRepository.save(loanModel);
                loanId = updatedLoanModel.getLoanId();
                updateChargesWithLoanId(loanRequest.getRequestId(), loanId);

                updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
                loanRequest.setLoanId(updatedLoanModel.getLoanId());
                loanRequest.setIsLoanRequest(false);
                loanRequest.setIsLoanRecord(true);
                loanRequest.setIsLoanDraft(false);
                loanRequest.setStatus(loanModel.getStatus());
                loanRequest.setApplicationStage(loanModel.getApplicationStage());
                loanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
                loanRequestRepository.save(loanRequest);
                updateLoanCollateralWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());
                updateAdditionalFacilityDetailsWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());

                auditMetaInfoDto.setLoanAmount(loanModel.getPrincipal().toString());
                auditMetaInfoDto.setLoanProductName(loanModel.getProductName());
                auditMetaInfoDto.setLoanEntryInformation(loanModel.getLoanId().toString());
                auditMetaInfoDto.setDisbursementDate(getLocalDate(loanModel.getDisburseDate()));
            }

            if (loanDisbursements != null && !loanDisbursements.isEmpty()) {
                UUID finalLoanId = loanId;
                loanDisbursements
                        .forEach(tranchModel -> {
                            tranchModel.setLoanId(finalLoanId);
                            loanTranchRepository.save(tranchModel);
                        });
                if (loanRequest.isTranchedDisbursementEnabled() && loanId != null) {
                    loanTranchRepository.findAllByRequestId(loanRequest.getRequestId()).stream()
                            .filter(tranche -> tranche.getLoanId() == null)
                            .forEach(tranche -> {
                                tranche.setLoanId(finalLoanId);
                                loanTranchRepository.save(tranche);
                            });
                }
            }

            Double totalDisbursedAmount = 0.0;
            if (loanId != null) {
                // log transaction requests payloads and responses into the respective disbursements records & chargesAndTax records
                updateAndSaveDisbursements(loanRequest, updatedLoanDisbursementModels, customerJournalRequestString, journalStatusResponse, businessDate);
                updateAndSaveChargesAndTaxes(loanRequest, customerJournalRequestString, journalStatusResponse, chargeAndTaxModels);
                if (equityContributionModels != null && equityContributionModels.size() > 0) {
                    equityContributionModels.forEach(equityContributionRepository::save);
                }

                totalDisbursedAmount = loanTranchRepository.findAllByLoanId(loanId).stream()
                        .filter(disbursement -> disbursement.getDisbursementStatus().equals(DisbursementStatusEnum.DISBURSED))
                        .mapToDouble(disbursement -> disbursement.getAmount().doubleValue())
                        .sum();

                if (totalDisbursedAmount > 0.00) {
                    boolean isTranchAddition = LoanRequestType.TRANCH_ADDITION.equals(loanRequest.getLoanRequestType());
                    LoanModel loanModel = updatedLoanModel;
                    if (isTranchAddition && loanRequest.getLoanId() != null && loanRepository.findByLoanId(loanRequest.getLoanId()).isPresent()) {
                        loanModel = loanRepository.findByLoanId(loanRequest.getLoanId()).get();
                    }
                    Timestamp trancheEffectiveDate = resolveTrancheEffectiveDate(loanRequest, loanId);

                    if (loanModel != null) {
                        loanModel.setDisburseAmount(BigDecimal.valueOf(totalDisbursedAmount));
                        loanModel.setStatus(LoanStatus.DISBURSED);
                        loanModel.setApplicationStage(LoanActivityState.PERFORMING);
                        loanModel.setIsLoanRecord(true);
                        loanModel.setIsLoanRequest(false);
                        if (loanModel.getInterestValueScheduledDate() == null && trancheEffectiveDate != null) {
                            loanModel.setInterestValueScheduledDate(trancheEffectiveDate);
                        }
                        loanModel.setLastModifiedBy(userProfile.getUsername());
                        loanModel.setLastModifiedById(userProfile.getId());
                        loanModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                        if (loanRequest.getDisburseDate() == null) {
                            loanModel.setDisburseDate(trancheEffectiveDate != null
                                    ? trancheEffectiveDate
                                    : Timestamp.valueOf(businessDate.atStartOfDay()));
                        }
                        commonUtil.checkAndUpdateLoanLoanEffectiveDate(loanModel, businessDate);
                        loanRepository.save(loanModel);
                    }
                    loanRequest.setDisburseAmount(BigDecimal.valueOf(totalDisbursedAmount));
                    if (loanRequest.getDisburseDate() == null) {
                        loanRequest.setDisburseDate(trancheEffectiveDate != null
                                ? trancheEffectiveDate
                                : Timestamp.valueOf(businessDate.atStartOfDay()));
                    }
                    loanRequest.setStatus(LoanStatus.DISBURSED);
                    loanRequest.setApplicationStage(LoanActivityState.PERFORMING);
                    loanRequest.setIsLoanRequest(false);
                    loanRequest.setIsLoanRecord(true);
                    if (loanRequest.getInterestValueScheduledDate() == null && trancheEffectiveDate != null) {
                        loanRequest.setInterestValueScheduledDate(trancheEffectiveDate);
                    }
                    loanRequest.setLastModifiedBy(userProfile.getUsername());
                    loanRequest.setLastModifiedById(userProfile.getId());
                    loanRequest.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                    loanRequestRepository.save(loanRequest);
                    // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                    if (!loanRequest.isCreditLine()) {
                        inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_DISBURSEMENT_EVENT,
                                true, loanId);
                    }
                }
            }
            //upon successful disbursement generate repayment schedule
            if (updatedLoanDisbursementModels != null && !updatedLoanDisbursementModels.isEmpty()) {
                BigDecimal newlyDisbursedAmount = updatedLoanDisbursementModels.stream()
                        .map(LoanTranchModel::getAmount)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                generateRepaymentSchedule(loanId, loanMap, newlyDisbursedAmount, loanRequest.isTranchedDisbursementEnabled());
            }
            if (!loanRequest.isCreditLine()) {
                emailNotificationService.sendLoanDisbursementEmailNotification(updatedLoanModel, totalDisbursedAmount);
            }
        } catch (Exception exception) {
            log.error("LoanDisbursementService | persistLoanDisbursementUpdatesOnSuccessfulJournalPosting | Exception occurred while updating loan request [requestId={}] | Exception {}", loanRequest.getRequestId(),
                    exception.getLocalizedMessage());
            exception.printStackTrace();
            throw exception;
        }
    }

    @Transactional
    public UUID updateLoanRequestAndCreateLoanRecord(LoanRequestModel loanRequest, Collection<LoanTranchModel> loanDisbursementTranches, AuditMetaInfoDto auditMetaInfoDto,
                                                     Map<String, String> loanMap, LocalDate businessDate) {
        UserProfileDto userProfile = getCurrentUserProfile();
        UUID loanId = loanRequest.getLoanId();

        if (loanRequest.getLoanId() == null && (loanDisbursementTranches == null ||
                loanDisbursementTranches.isEmpty()) &&
                TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod())) {

            LoanModel loanModel = new LoanModel();
            BeanUtils.copyProperties(loanRequest, loanModel);
            if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                    (loanDisbursementTranches == null || loanDisbursementTranches.isEmpty())) {
                loanModel.setStatus(LoanStatus.APPROVED);
                loanModel.setApplicationStage(LoanActivityState.APPROVED);
            } else {
                loanModel.setStatus(LoanStatus.DISBURSED);
                loanModel.setApplicationStage(LoanActivityState.PERFORMING);
                if(loanRequest.getDisburseDate() != null) {
                    loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                }
                commonUtil.checkAndUpdateLoanLoanEffectiveDate(loanModel, businessDate);
            }
            loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
            loanModel.setIsLoanRecord(true);
            loanModel.setIsLoanRequest(false);
            LoanModel updatedLoanModel = loanRepository.save(loanModel);
            //classify loan
//            commonUtil.loanPerformance(updatedLoanModel,LocalDate.now());
            loanId = updatedLoanModel.getLoanId();
            updateChargesWithLoanId(loanRequest.getRequestId(), loanId);

            updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
            loanRequest.setLoanId(updatedLoanModel.getLoanId());
            loanRequest.setIsLoanRequest(false);
            loanRequest.setIsLoanRecord(true);
            loanRequest.setIsLoanDraft(false);
            loanRequest.setStatus(loanModel.getStatus());
            loanRequest.setApplicationStage(loanModel.getApplicationStage());
            loanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
            loanRequestRepository.save(loanRequest);
            updateLoanCollateralWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());
            updateAdditionalFacilityDetailsWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());

            auditMetaInfoDto.setLoanAmount(loanModel.getPrincipal().toString());
            auditMetaInfoDto.setLoanProductName(loanModel.getProductName());
            auditMetaInfoDto.setLoanEntryInformation(loanModel.getLoanId().toString());
        }
        return loanId;
    }

    private void updateLoanCollateralWithLoanId(UUID requestId, UUID loanId) {
        loanAssetRepository.findAllByRequestId(requestId).stream()
                .peek(loanRequest -> {
                    loanRequest.setLoanId(loanId);
                    loanRequest.setIsRequest(false);
                })
                .forEach(loanAssetRepository::save);
    }
    private void updateAdditionalFacilityDetailsWithLoanId(UUID requestId, UUID loanId) {
        additionalFacilityDetailsRepo.findByRequestId(requestId).stream()
                .peek(additionalDetails -> additionalDetails.setLoanId(loanId))
                .forEach(additionalFacilityDetailsRepo::save);
    }

    private void updateChargesWithLoanId(UUID loanRequestId, UUID loanId) {
        try {
            if (loanId != null && loanRequestId != null) {
                List<ChargeModel> charges = chargeModelRepository.findAllByLoanRequestId(loanRequestId);
                if (!charges.isEmpty()) {
                    List<ChargeModel> updatedCharges = charges.stream()
                            .filter(charge -> StringUtils.isNotEmpty(String.valueOf(charge.getLoanId())))
                            .map(charge -> {
                                charge.setLoanId(loanId);
                                return charge;
                            }).collect(Collectors.toList());
                    chargeModelRepository.saveAll(updatedCharges);
                }
            }
        } catch (Exception exception) {
            log.error("LoanDisbursementService | updateChargesWithLoanId | Exception {}", exception.getLocalizedMessage());
        }
    }

    private void updateAndSaveDisbursements(LoanRequestModel loanRequest, Collection<LoanTranchModel> updatedLoanDisbursementModels, String customerJournalRequestString,
                                            JournalResponseStatus journalStatusResponse, LocalDate businessDate) {
        UserProfileDto userProfile = getCurrentUserProfile();
        LocalDateTime modifiedAt = LocalDateTime.now();
        updatedLoanDisbursementModels
                .forEach(disbursement -> {
                    disbursement.setJournal_request_body(customerJournalRequestString);
                    disbursement.setJournal_response_body(journalStatusResponse.getJournal_response_body());
                    disbursement.setDisbursementStatus(journalStatusResponse.is_posting_success() ? DisbursementStatusEnum.DISBURSED : DisbursementStatusEnum.PENDING);
                    disbursement.setDisbursed(journalStatusResponse.is_posting_success());
                    disbursement.setLastModifiedBy(userProfile.getUsername());
                    disbursement.setLastModifiedById(userProfile.getId());
                    disbursement.setLastModifiedDate(modifiedAt);
                    if (journalStatusResponse.is_posting_success()) {
                        disbursement.setDisbursedDate(businessDate.atStartOfDay());
                    }
                    loanTranchRepository.save(disbursement);
                });
    }

    private void updateAndSaveChargesAndTaxes(LoanRequestModel loanRequest, String customerJournalRequestString,
                                              JournalResponseStatus journalStatusResponse, Collection<ChargeAndTaxModel> chargeAndTaxModels) {
        chargeAndTaxModels
                .forEach(chargeAndTaxModel -> {
                    chargeAndTaxModel.setJournalPosted(journalStatusResponse.is_posting_success());
                    chargeAndTaxModel.setChargeTaxRequestJson(customerJournalRequestString);
                    chargeAndTaxModel.setChargeTaxResponseJson(journalStatusResponse.getJournal_response_body());
                    chargeAndTaxModel.setDateCreated(LocalDateTime.now());
                    chargeAndTaxModel.setCreatedBy(loanRequest.getCreatedBy());
                    chargeAndTaxModel.setCreatedById(loanRequest.getCreatedById());
                    chargeAndTaxModel.setLoanId(loanRequest.getLoanId());
                    chargesAndTaxesRepository.save(chargeAndTaxModel);
                });
    }


    private void updateLoanRestructureWithLoanId(LoanRequestModel loanRequestModel, LoanModel loanModel, UserProfileDto userProfile) {

        Optional<LoanRestructuring> optionalLoanRestructuring = loanRestructuringRepository.findByLoanRequestId(loanRequestModel.getRequestId());
        if (optionalLoanRestructuring.isEmpty()) {
            log.error("LoanRestructuring not found for loanRequestId: {}", loanRequestModel.getRequestId());
            return;
        }

        String modifier = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        LoanRestructuring loanRestructuring = optionalLoanRestructuring.get();
        loanRestructuring.setLoanId(loanModel.getLoanId());
        loanRestructuring.setLastModifiedBy(modifier);
        loanRestructuring.setLastModifiedDate(getCurrentTimestamp());
        loanRestructuring.setLastModifiedById(userProfile.getId());
        loanRestructuringRepository.save(loanRestructuring);
    }

    @Async
    protected void generateRepaymentSchedule(UUID loanId, Map<String, String> loanMap,
                                             BigDecimal newlyDisbursedAmount,
                                             boolean tranchedDisbursementEnabled) {
        if (tranchedDisbursementEnabled && !shouldGenerateTrancheRepaymentSchedule(loanId)) {
            return;
        }

        if (tranchedDisbursementEnabled) {
            loanRepaymentScheduleService.generateLoanRepaymentScheduleForTrancheDisbursement(loanId, newlyDisbursedAmount);
        } else {
            loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, false, false, false, false);
        }

        Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection = loanRepaymentScheduleRepository.findByLoanId(loanId);
        LocalDate dueDate = getLongestDueDateForLoanId(repaymentScheduleModelCollection, loanId);
        loanMap.put("MaturityDate", Timestamp.valueOf(dueDate.atStartOfDay()).toString());

        Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
        if (loanOptional.isPresent()) {
            LoanModel loan = loanOptional.get();
            loan.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));
            loanRepository.save(loan);
        }

    }

    private boolean shouldGenerateTrancheRepaymentSchedule(UUID loanId) {
        Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
        if (loanOptional.isEmpty()) {
            return true;
        }

        LoanModel loan = loanOptional.get();
        if (!loan.isTranchedDisbursementEnabled()
                || (!TrancheRepaymentStrategy.AFTER_FULL_DISBURSEMENT.equals(loan.getTrancheRepaymentStrategy())
                && !TrancheRepaymentStrategy.AFTER_FIRST_TRANCHE.equals(loan.getTrancheRepaymentStrategy()))) {
            return true;
        }

        return loanRepaymentScheduleRepository.findByLoanId(loanId).isEmpty();
    }

    private Timestamp resolveTrancheEffectiveDate(LoanRequestModel loanRequest, UUID loanId) {
        if (!loanRequest.isTranchedDisbursementEnabled() || loanRequest.getInterestValueScheduledDate() != null) {
            return null;
        }

        List<LoanTranchModel> tranches = loanId != null
                ? loanTranchRepository.findAllByLoanId(loanId)
                : loanTranchRepository.findAllByRequestId(loanRequest.getRequestId());
        if (tranches.isEmpty()) {
            return null;
        }

        if (TrancheRepaymentStrategy.AFTER_FULL_DISBURSEMENT.equals(loanRequest.getTrancheRepaymentStrategy())) {
            return tranches.stream()
                    .map(LoanTranchModel::getScheduledDisbursementDate)
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .map(Timestamp::valueOf)
                    .orElse(null);
        }

        return tranches.stream()
                .map(LoanTranchModel::getScheduledDisbursementDate)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .map(Timestamp::valueOf)
                .orElse(null);
    }

    public LocalDate getLongestDueDateForLoanId(Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection, UUID loanId) {
        Optional<LoanRepaymentScheduleModel> result = repaymentScheduleModelCollection.stream()
                .filter(repaymentSchedule -> repaymentSchedule.getLoanId().equals(loanId))
                .max(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate));

        return result.map(LoanRepaymentScheduleModel::getDueDate).orElse(null);
    }

    private boolean isDisbursementToOtherCustomerAccount(LoanRequestModel loanRequestModel) {
        return (loanRequestModel.getOtherAcctNo() != null && (!loanRequestModel.getDisburseAcct().equals(loanRequestModel.getOtherAcctNo()) || !loanRequestModel.getRepaymentAcct().equals(loanRequestModel.getOtherAcctNo())) &&
                loanRequestModel.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER));
    }

    public void applyUpfrontChargeDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanTranchModel loanDisbursement,
                                                            BigDecimal approvedPrincipleAmount, ProductResponseDto productResponseDto,
                                                            AccountEventEnum eventName,
                                                            List<TransactionJournalDto.CreditEntries> chargeCreditEntries,
                                                            List<TransactionJournalDto.DebitEntries> chargeDebitEntries,
                                                            List<TransactionJournalDto.CreditEntries> taxCreditEntries,
                                                            List<TransactionJournalDto.DebitEntries> taxDebitEntries,
                                                            Collection<ChargeAndTaxModel> chargeAndTaxModels,
                                                            String recipientAccountNumber
    ) {

        List<ChargeResponseDto> listOfChargesAndTaxes;
        log.info("loanDetailDto.isApplyDefaultProductFees(): " + loanDetailDto.isApplyDefaultProductFees());

        try {
            if (loanDetailDto.isApplyDefaultProductFees()) {
                listOfChargesAndTaxes = formulateChargeResponseDto(productResponseDto, eventName);
            } else {
                listOfChargesAndTaxes = chargeService.getAllChargesByLoanIdOrRequestId(loanDetailDto.getId());
            }
            if (listOfChargesAndTaxes != null && !listOfChargesAndTaxes.isEmpty()) {
                log.info("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | chargeAndTaxResponseDto | object: {}", objectMapper.writeValueAsString(listOfChargesAndTaxes));
                listOfChargesAndTaxes.stream()
                        .filter((charge) -> charge.getAccountingEventType().equals(eventName) && charge.getCharge_value() != null)
                        .forEach((charge) -> {

                            BigDecimal totalPayableCharge = calculateTotalPayableChargesOnLoan(charge.getCharge_value(), approvedPrincipleAmount);
                            String disbursementType = (loanDetailDto.isTranchEnabled() ? "Tranch Disbursement" : "Principal Disbursement");

                            // If charge is > 0 then create a journal for the charge
                            if (totalPayableCharge.compareTo(BigDecimal.ZERO) > 0) {
                                ImpactedLedgerDto ledger = extractAccountLedger(charge.getImpactedLedgers());
                                if (ledger != null && ledger.getLedgerCode() != null) {
                                    String revenueLedger = ledger.getLedgerCode();
                                    TransactionJournalDto.CreditEntries chargeCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                            .creditAmount(roundBigDecimalAmount(totalPayableCharge))
                                            .creditNarration(String.format("%s - %s - Loan Ref: %s ", disbursementType, charge.getName(), loanDetailDto.getLoanAccount()))
                                            .creditAccountNumber(revenueLedger)
                                            .build();

                                    // create debit entry - that will later be posted to the journal
                                    TransactionJournalDto.DebitEntries chargeDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                            .debitAmount(roundBigDecimalAmount(totalPayableCharge))
                                            .debitNarration(String.format("%s - %s deduction for Loan Ref: %s ", disbursementType, charge.getName(), loanDetailDto.getLoanAccount()))
                                            .debitAccountNumber(recipientAccountNumber)
                                            .build();

                                    chargeCreditEntries.add(chargeCreditEntry);
                                    chargeDebitEntries.add(chargeDebitEntry);
                                    String accessToken = CommonUtil.getCurrentUserToken();
                                    // create a chargeAndTax object representing the transaction that will later be logged into the database
                                    ChargeAndTaxModel chargeModel = createChargeObjectAppendToCollections(loanDetailDto, loanDisbursement, charge, totalPayableCharge);
                                    chargeAndTaxModels.add(chargeModel);
                                    // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                    if (charge.getChargeApplicableTaxArray() != null) {
                                        charge.getChargeApplicableTaxArray().stream()
                                                .forEach((applicableTax) -> {

                                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTaxId().toString(), prependBearerToAccessToken(accessToken));
                                                    if (taxResponseBodyDto != null) {
                                                        BigDecimal totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);

                                                        Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> taxLedger = CommonUtil
                                                                .getTaxLedgerCode(taxResponseBodyDto.getData().getTax_impacted_ledgers());

                                                        if (taxLedger.isPresent() && totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
                                                            TransactionJournalDto.CreditEntries taxCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                                                    .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                                                    .creditNarration(String.format("%s - %s applicable to - Loan Ref: %s ", disbursementType, applicableTax.getTaxName(), loanDetailDto.getLoanAccount()))
                                                                    .creditAccountNumber(taxLedger.get().getLedger_code())
                                                                    .build();

                                                            TransactionJournalDto.DebitEntries taxDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                                                    .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                                                    .debitNarration(String.format("%s - %s applicable to  - Loan Ref: %s ", disbursementType, applicableTax.getTaxName(), loanDetailDto.getLoanAccount()))
                                                                    .debitAccountNumber(debitCustomerAccountForTax ? loanDetailDto.getPrimaryAccount() : revenueLedger)
//                                                                    .debitAccountNumber(revenueLedger)
                                                                    .build();
                                                            taxCreditEntries.add(taxCreditEntry);
                                                            taxDebitEntries.add(taxDebitEntry);
                                                            // create a tax object representing the transaction that will later be logged into the database
                                                            ChargeAndTaxModel taxModel = createTaxObjectAppendToCollections(loanDetailDto, loanDisbursement, taxResponseBodyDto, totalPayableTax);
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
            log.error("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | Exception occurred calculating disbursement charges {}", exception.getLocalizedMessage());
        }
    }

    public List<ChargeResponseDto> formulateChargeResponseDto(ProductResponseDto productResponseDto, AccountEventEnum eventName) {
        List<ChargeResponseDto> listOfChargesAndTaxes = new ArrayList<>();
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach(charge -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));

                            List<ChargeValue> chargeValues = new ArrayList<>();
                            List<ChargeApplicableTaxDto> taxes = new ArrayList<>();
                            List<ImpactedLedgerDto> impactedLedgers = new ArrayList<>();

                            if (chargeResponseBodyDto.getData().getChargeValue() != null) {
                                chargeResponseBodyDto.getData().getChargeValue()
                                        .forEach(chargeValue -> {
                                            ChargeValue chargeValueDto = new ChargeValue();
                                            chargeValueDto.setCharge_amount(chargeValue.getCharge_amount());
                                            chargeValueDto.setCharge_interval(chargeValue.isCharge_interval());
                                            chargeValueDto.setCharge_amount_type(chargeValue.getCharge_amount_type());
                                            chargeValueDto.setCharge_type(chargeValue.getCharge_type());
                                            chargeValueDto.setCharge_interval_value(chargeValue.getCharge_interval_value());
                                            chargeValueDto.setCompare_charge_parameter(chargeValue.getCompare_charge_parameter());
                                            chargeValueDto.setCompare_charge_currency_value(chargeValue.getCompare_charge_currency_value());
                                            chargeValueDto.setCompare_charge_percentage_value(chargeValue.getCompare_charge_percentage_value());
                                            chargeValueDto.setMaximum_transaction_value(chargeValue.getMaximum_transaction_value());
                                            chargeValueDto.setMinimum_transaction_value(chargeValue.getMinimum_transaction_value());
                                            chargeValues.add(chargeValueDto);
                                        });
                            }

                            if (chargeResponseBodyDto.getData().getChargeApplicableTax() != null) {
                                chargeResponseBodyDto.getData().getChargeApplicableTax()
                                        .forEach(applicableTax -> {
                                            ChargeApplicableTaxDto applicableTaxDto = new ChargeApplicableTaxDto();
                                            applicableTaxDto.setTaxId(UUID.fromString(applicableTax.getChargeApplicableTaxes().get(0).getTaxId()));
                                            applicableTaxDto.setTaxName(applicableTax.getChargeApplicableTaxes().get(0).getTaxName());
                                            taxes.add(applicableTaxDto);
                                        });
                            }

                            if (chargeResponseBodyDto.getData().getChargeImpactedLedgers() != null) {
                                chargeResponseBodyDto.getData().getChargeImpactedLedgers()
                                        .forEach(impactedLedger -> {
                                            ImpactedLedgerDto impactedLedgerDto = new ImpactedLedgerDto();
                                            impactedLedgerDto.setLedgerId(UUID.fromString(impactedLedger.getLedgerId()));
                                            impactedLedgerDto.setLedgerName(impactedLedger.getLedgerName());
                                            impactedLedgerDto.setLedgerCode(impactedLedger.getLedgerCode());
                                            impactedLedgers.add(impactedLedgerDto);
                                        });
                            }

                            ChargeResponseDto chargeResponseDto = ChargeResponseDto.builder()
                                    .name(chargeResponseBodyDto.getData().getName())
                                    .currency(chargeResponseBodyDto.getData().getCurrency())
                                    .currencyId(chargeResponseBodyDto.getData().getCurrencyId())
                                    .charge_value(chargeValues)
                                    .impactedLedgers(impactedLedgers)
                                    .chargeApplicableTaxArray(taxes)
                                    .accountingEventType(eventName)
                                    .build();

                            listOfChargesAndTaxes.add(chargeResponseDto);
                        });
            }
        }
        return listOfChargesAndTaxes;
    }

    @Transactional
    public void applyUpfrontTaxDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanTranchModel disbursementModel,
                                                         BigDecimal approvedPrincipleAmount, final ProductResponseDto productResponseDto,
                                                         AccountEventEnum eventName, List<TransactionJournalDto.CreditEntries> taxCreditEntries,
                                                         List<TransactionJournalDto.DebitEntries> taxDebitEntries, Collection<ChargeAndTaxModel> chargeAndTaxModels,
                                                         List<TransactionJournalDto.CreditEntries> chargeAndCreditEntries
    ) {

        String disbursementType = (loanDetailDto.isTranchEnabled() ? "Tranch Disbursement" : "Principal Disbursement");
        String accessToken = CommonUtil.getCurrentUserToken();
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Iterate through all applied tax, calculate the tax amount charged, create a journal and add to the customerJournalList
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), prependBearerToAccessToken(accessToken));
                            if (taxResponseBodyDto != null) {
                                BigDecimal totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), approvedPrincipleAmount);

                                Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> taxLedger = CommonUtil
                                        .getTaxLedgerCode(taxResponseBodyDto.getData().getTax_impacted_ledgers());

                                // If totalPayableTax is > 0 then create a journal for the charge

                                if (taxLedger.isPresent() && totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {

                                    // 1) CREDIT: Tax liability ledger
                                    TransactionJournalDto.CreditEntries taxCreditEntry =
                                            TransactionJournalDto.CreditEntries.builder()
                                                    .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                                    .creditNarration(String.format("%s - %s - Loan: %s - Loan Ref: %s",
                                                            disbursementType,
                                                            taxResponseBodyDto.getData().getName(),
                                                            loanDetailDto.getLoanProductName(),
                                                            loanDetailDto.getLoanAccount()))
                                                    .creditAccountNumber(taxLedger.get().getLedger_code())
                                                    .build();

                                    // 2) DEBIT: the account being reduced (pick ONE)
                                    String deductionAccountNumber = null;


                                    if (chargeAndCreditEntries != null && !chargeAndCreditEntries.isEmpty()) {
                                        // pick the first credit entry account (or better: pass the disbursement customer credit account explicitly)
                                        deductionAccountNumber = chargeAndCreditEntries.get(0).getCreditAccountNumber();
                                    }else{
                                        deductionAccountNumber = loanDetailDto.getPrimaryAccount();
                                    }

                                    if (deductionAccountNumber == null || deductionAccountNumber.isBlank()) {
                                        throw new InternalErrorException("Unable to determine deduction account for upfront tax deduction.");
                                    }

                                    if (deductionAccountNumber == null || deductionAccountNumber.isBlank()) {
                                        throw new InternalErrorException("Unable to determine deduction account for upfront tax deduction.");
                                    }

                                    TransactionJournalDto.DebitEntries taxDebitEntry =
                                            TransactionJournalDto.DebitEntries.builder()
                                                    .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                                    .debitNarration(String.format("%s - %s deduction - Loan: %s - Loan Ref: %s",
                                                            disbursementType,
                                                            taxResponseBodyDto.getData().getName(),
                                                            loanDetailDto.getLoanProductName(),
                                                            loanDetailDto.getLoanAccount()))
                                                    .debitAccountNumber(deductionAccountNumber)
                                                    .build();

                                    taxDebitEntries.add(taxDebitEntry);
                                    taxCreditEntries.add(taxCreditEntry);

                                    ChargeAndTaxModel taxModel =
                                            createTaxObjectAppendToCollections(loanDetailDto, disbursementModel, taxResponseBodyDto, totalPayableTax);
                                    chargeAndTaxModels.add(taxModel);
                                }
                            }
                        });
            }
        }
    }

    public ChargeAndTaxModel createChargeObjectAppendToCollections(LoanDetailDto loanDetailDto, LoanTranchModel disbursementModel,
                                                                   ChargeResponseDto charge, BigDecimal totalPayableCharge) {

        ChargeValue chargeValue = charge.getCharge_value().stream().findFirst().get();
        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setName(charge.getName());
        chargeModel.setChargeAmountType(chargeValue.getCharge_amount_type().name());
        chargeModel.setCharge(totalPayableCharge);
        chargeModel.setLedger(charge.getImpactedLedgers().get(0).getLedgerCode());
        chargeModel.setDescription("Upfront " + charge.getName() + " on loan disbursement");
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setJournalPosted(false);
        chargeModel.setDisbursementId(disbursementModel);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loanDetailDto.getCreatedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        if (disbursementModel != null && disbursementModel.getLoanId() != null) {
            chargeModel.setLoanId(disbursementModel.getLoanId());
        }
        return chargeModel;
    }

    public ChargeAndTaxModel createTaxObjectAppendToCollections(LoanDetailDto loanDetailDto, LoanTranchModel disbursementModel,
                                                                TaxResponseBodyDto taxResponseBodyDto, BigDecimal totalTaxCharge) {

        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setName(taxResponseBodyDto.getData().getName());
        chargeModel.setCharge(totalTaxCharge);
        chargeModel.setLedger(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code());
        chargeModel.setDescription("Upfront Tax on loan disbursement");
        chargeModel.setDescription("Tax charge for :" + taxResponseBodyDto.getData().getName());
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setJournalPosted(false);
        chargeModel.setDisbursementId(disbursementModel);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loanDetailDto.getCreatedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        if (disbursementModel != null && disbursementModel.getLoanId() != null) {
            chargeModel.setLoanId(disbursementModel.getLoanId());
        }
        return chargeModel;
    }

    public BigDecimal getTotalTaxAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                       String eventName, BigDecimal amount, final String accessToken) {

        BigDecimal totalPayableTax = BigDecimal.ZERO;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableTax = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes) && entry.getEvent().equalsIgnoreCase(eventName))
                        .map((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), prependBearerToAccessToken(accessToken));
                            return calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                        }).reduce(BigDecimal.ZERO, BigDecimal::add);
            }
        }
        return totalPayableTax;
    }

    public BigDecimal getTotalChargesAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                           String eventName, BigDecimal amount, final String accessToken) {

        BigDecimal totalPayableCharges = BigDecimal.ZERO;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableCharges = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .map((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), prependBearerToAccessToken(accessToken));
                            return calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getChargeValue(), amount);
                        })
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
            }
        }

        return totalPayableCharges;
    }

    public BigDecimal getTotalTaxAppliedToChargesPerAccountEvent(final ProductResponseDto productResponseDto,
                                                                 String eventName, BigDecimal amount, final String accessToken) {

        BigDecimal totalPayableTaxOnCharges = BigDecimal.ZERO;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {

                for (ChargesTaxesPenaltyDto charge : chargeAndTaxResponseDto.getChargesTaxesPenalties()) {
                    if (charge.getApplicableType().equals(ChargeAndTaxApplicableType.Charges) && charge.getEvent().equalsIgnoreCase(eventName)) {
                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), prependBearerToAccessToken(accessToken));

                        totalPayableTaxOnCharges = chargeResponseBodyDto.getData().getChargeApplicableTax().stream()
                                .map((applicableTax) -> {
                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getChargeApplicableTaxes().get(0).getTaxId(), prependBearerToAccessToken(accessToken));
                                    return calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                                }).reduce(BigDecimal.ZERO, BigDecimal::add);
                    }
                }
            }
        }
        return totalPayableTaxOnCharges;
    }

    @SneakyThrows
    public BigDecimal calculateTotalPayableChargesOnLoan(Collection<ChargeValue> chargeValues, BigDecimal principleAmount) {
        log.info("LoanDisbursementService | calculateTotalPayableChargesOnLoan | calculate charge on loan of {}", objectMapper.writeValueAsString(chargeValues));

        BigDecimal totalCharge = BigDecimal.ZERO;

        for (ChargeValue chargeValue : chargeValues) {
            String chargeType = chargeValue.getCharge_type().toLowerCase();
            ChargeType applicableAmountType = chargeValue.getCharge_amount_type();
            BigDecimal chargeAmount = chargeValue.getCharge_amount() != null ? new BigDecimal(String.valueOf(chargeValue.getCharge_amount())) : BigDecimal.ZERO;

            switch (chargeType) {
                case FIXED_CHARGE_TYPE -> {
                    BigDecimal percentageValue = chargeValue.getCharge_amount()
                            .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    BigDecimal perIntervalChargeAmount = chargeValue.getCharge_interval_value();

                    int totalIntervals = 0;
                    if (perIntervalChargeAmount.intValue() > 0) {
                        totalIntervals = principleAmount.divide(perIntervalChargeAmount, 3, RoundingMode.HALF_DOWN).intValue();
                    }
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(BigDecimal.valueOf(IntStream.range(0, totalIntervals)
                                    .mapToObj(interval -> perIntervalChargeAmount.multiply(percentageValue))
                                    .mapToDouble(BigDecimal::doubleValue)
                                    .sum()));
                        } else {
                            totalCharge = totalCharge.add(percentageValue.multiply(principleAmount));
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(chargeAmount.multiply(new BigDecimal(totalIntervals)));
                        } else {
                            totalCharge = totalCharge.add(chargeValue.getCharge_amount());
                        }
                    }
                }
                case VARIABLE_CHARGE_TYPE -> {
                    BigDecimal perIntervalChargeAmount = chargeValue.getCharge_interval_value();
                    BigDecimal maximumTransactionValue = chargeValue.getMaximum_transaction_value();
                    BigDecimal minimumTransactionValue = chargeValue.getMinimum_transaction_value();

                    if (principleAmount.compareTo(minimumTransactionValue) <= 0) {
                        continue;
                    }

                    boolean principalWithinTransactionRange = principleAmount.compareTo(minimumTransactionValue) > 0 && principleAmount.compareTo(maximumTransactionValue) < 0;
                    BigDecimal totalIntervals = BigDecimal.ZERO;
                    if (perIntervalChargeAmount.intValue() > 0) {
                        totalIntervals = maximumTransactionValue.subtract(minimumTransactionValue)
                                .divide(perIntervalChargeAmount, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    }
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        BigDecimal percentageValue = chargeValue.getCharge_amount()
                                .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

                        if (principalWithinTransactionRange && perIntervalChargeAmount.intValue() > 0) {
                            totalIntervals = principleAmount.subtract(minimumTransactionValue).divide(perIntervalChargeAmount, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                        }
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(minimumTransactionValue.multiply(percentageValue).multiply(totalIntervals));
                        } else {
                            totalCharge = totalCharge.add(percentageValue.multiply(maximumTransactionValue.subtract(minimumTransactionValue)));
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(chargeAmount.multiply(totalIntervals));
                        } else {
                            totalCharge = totalCharge.add(chargeValue.getCharge_amount());
                        }
                    }
                }
                case COMPARE_CHARGE_TYPE -> {
                    BigDecimal percentageValue = chargeValue.getCompare_charge_percentage_value()
                            .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    chargeAmount = chargeValue.getCompare_charge_currency_value();
                    BigDecimal computedPercentageCharge = percentageValue.multiply(principleAmount);

                    if (chargeValue.getCompare_charge_parameter().equalsIgnoreCase(LARGEST_OF_COMPARE_PARAMETER)) {
                        totalCharge = totalCharge.add(computedPercentageCharge.max(chargeAmount));
                    } else {
                        totalCharge = totalCharge.add(computedPercentageCharge.min(chargeAmount));
                    }
                }
            }
        }
        return totalCharge;
    }


    public BigDecimal calculateTotalPayableTaxChargeOnLoan(Collection<TaxResponseBodyDto.TaxData.TaxValue> applicableTaxValues,
                                                           BigDecimal principleAmount) {

        BigDecimal totalTax = BigDecimal.ZERO;
        for (TaxResponseBodyDto.TaxData.TaxValue taxValue : applicableTaxValues) {
            if (taxValue.getTax_amount() != null) {
                String taxType = taxValue.getTax_type().toLowerCase();
                ChargeType applicableAmountType = taxValue.getTax_amount_type();
                BigDecimal taxAmount = taxValue.getTax_amount() != null ? new BigDecimal(taxValue.getTax_amount()) : BigDecimal.ZERO;

                switch (taxType) {
                    case FIXED_TAX_TYPE -> {
                        BigDecimal perIntervalTaxAmount = taxValue.getTax_interval_value() != null ? new BigDecimal(taxValue.getTax_interval_value()) : BigDecimal.ZERO;
                        int totalIntervals = 0;
                        if (perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = principleAmount.divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN).intValue();
                        }
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            BigDecimal percentageValue = new BigDecimal(taxValue.getTax_amount()).divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);

                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(BigDecimal.valueOf(
                                        IntStream.range(0, totalIntervals)
                                                .mapToObj(interval -> perIntervalTaxAmount.multiply(percentageValue))
                                                .mapToDouble(BigDecimal::doubleValue)
                                                .sum()));
                                totalTax = totalTax.add(principleAmount.remainder(perIntervalTaxAmount).multiply(percentageValue));
                            } else {
                                totalTax = totalTax.add(percentageValue.multiply(principleAmount));
                            }
                        } else {
                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(taxAmount.multiply(new BigDecimal(totalIntervals)));
                            } else {
                                totalTax = totalTax.add(new BigDecimal(String.valueOf(taxAmount)));
                            }
                        }
                    }
                    case VARIABLE_TAX_TYPE -> {
                        if (principleAmount.compareTo(new BigDecimal(taxValue.getMinimum_transaction_value() != null ? taxValue.getMinimum_transaction_value() : "0.0")) <= 0) {
                            continue;
                        }

                        BigDecimal perIntervalTaxAmount = new BigDecimal(taxValue.getTax_interval_value());
                        BigDecimal maximumTransactionValue = new BigDecimal(taxValue.getMaximum_transaction_value() != null ? taxValue.getMaximum_transaction_value() : "0.0");
                        BigDecimal minimumTransactionValue = new BigDecimal(taxValue.getMinimum_transaction_value() != null ? taxValue.getMinimum_transaction_value() : "0.0");

                        boolean isPrincipalWithinTransactionRange = principleAmount.compareTo(minimumTransactionValue) > 0 && principleAmount.compareTo(maximumTransactionValue) < 0;
                        BigDecimal totalIntervals = BigDecimal.ZERO;
                        if (principleAmount.compareTo(maximumTransactionValue) > 0 && perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = maximumTransactionValue.subtract(minimumTransactionValue).divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN);
                        } else if (isPrincipalWithinTransactionRange && perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = principleAmount.subtract(minimumTransactionValue).divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN);
                        }
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            BigDecimal percentageValue = new BigDecimal(taxValue.getTax_amount()).divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);

                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(BigDecimal.valueOf(
                                        IntStream.range(0, totalIntervals.intValue())
                                                .mapToObj(interval -> minimumTransactionValue.multiply(percentageValue))
                                                .mapToDouble(BigDecimal::doubleValue)
                                                .sum()));
                            } else {
                                totalTax = totalTax.add(percentageValue.multiply(maximumTransactionValue.subtract(minimumTransactionValue)));
                            }
                        } else {
                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(taxAmount.multiply(totalIntervals));
                            } else {
                                totalTax = totalTax.add(new BigDecimal(String.valueOf(taxAmount)));
                            }
                        }
                    }
                    case COMPARE_TAX_TYPE -> {
                        BigDecimal percentageValue = new BigDecimal(taxValue.getCompare_tax_percentage_value() != null ? taxValue.getCompare_tax_percentage_value() : "0.0").divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);
                        BigDecimal computedPercentageCharge = percentageValue.multiply(principleAmount);
                        totalTax = totalTax.add(computedPercentageCharge.max(new BigDecimal(String.valueOf(taxAmount))));
                    }
                }
            }
        }
        return roundBigDecimalAmount(totalTax);
    }

    @SneakyThrows
    public JournalResponseStatus postJournalEntry(TransactionJournalDto transactionJournalDto) {

        JournalResponseStatus journalResponseStatus;
        String errors = null;
        String requestId = transactionJournalDto.getRequestId();
        ResponseEntity<String> response;
        try {
            log.info("postJournalEntry() invoked with payload: {}", objectMapper.writeValueAsString(transactionJournalDto));
            log.info("Credit account number used:{}", transactionJournalDto.getCreditEntries().get(0).getCreditAccountNumber());
            log.info("Debit account number used:{}", transactionJournalDto.getDebitEntries().get(0).getDebitAccountNumber());
            response = transactionJournalCreatorClient.createTransactionJournalEntry(
                    transactionJournalDto,
                    journalPostingCallerName,
                    journalPostingCallerId
            );

            JsonNode journalResponseNode = getJsonNode(response);

            log.info("postJournalEntry() received response: {}", response.getBody());

            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            errors = journalResponseNode.has("Errors") ? "Errors" : "errors";
            String errorMessage = journalResponseNode.has("ErrorMessage") ? "ErrorMessage" : "errorMessage";
            String value = journalResponseNode.has("Value") ? "Value" : "value";
            String transactionId = journalResponseNode.has("TransactionId") ? "TransactionId" : "transactionId";
            String journalTransactionId  = "";

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get(value).get(transactionId).asText();
                log.info("Journal posted successfully: Success code: {} Response Message Body: {}", response.getStatusCode(), response.getBody());
            }else{
                errorMessage = journalResponseNode.get(errorMessage).asText();
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(journalResponseNode.toString())
                    .error_message(errorMessage)
                    .build();

        } catch (Exception exception) {
            log.error("An error occurred while trying to post journal transaction: Exception details: {},  {}", (StringUtils.isEmpty(errors) ? exception.getLocalizedMessage() : errors), objectMapper.writeValueAsString(transactionJournalDto));
            throw exception;
        }
        return journalResponseStatus;
    }

    public void journalReversal(final String transactionId) {

        UserProfileDto userProfileDto = getCurrentUserProfile();
        String errors = null;
        int max_retries = 3;
        int retryCount = 0;
        Boolean isSuccess = Boolean.FALSE;
        String token = CommonUtil.getCurrentUserToken();
        Map<Integer, String> retrySequenceMap = Map.of(
                1,"1st",
                2,"2nd & last");
        try {

            JournalTransactionReversalDto journalReversalPayload = JournalTransactionReversalDto.builder()
                    .transactionId(transactionId)
                    .modifiedBy(userProfileDto.getUsername() != null ? userProfileDto.getUsername() : (userProfileDto.getFirstname() + " "+ userProfileDto.getLastname()))
                    .build();
            log.info("LoanDisbursementService | journalReversal | initiating journal reversal for transaction [transactionId = {}]", transactionId);
            String isSuccessLabel;
            JsonNode journalResponseNode = null;
            ResponseEntity<String> journalResponse = null;

            while ((retryCount < max_retries) &&  !isSuccess) {
                if (retryCount > 0) {
                    log.info("LoanDisbursementService | journalReversal | {} retry", retrySequenceMap.getOrDefault(retryCount, "1st"));
                }

                journalResponse = journalTransactionReversalClient.reverseJournalTransaction(journalReversalPayload, token);
                log.info("LoanDisbursementService | journalReversal | journal response: {}", journalResponse.getBody());
                journalResponseNode = getJsonNode(journalResponse);
                isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
                if (!journalResponseNode.get(isSuccessLabel).asBoolean()) {
                    log.error("LoanDisbursementService | journalReversal | journal transaction reversal failed for transaction [transactionId={}} | response Message Body: {}",
                            transactionId, journalResponse.getBody());
                } else {
                    isSuccess = Boolean.TRUE;
                    log.info("LoanDisbursementService | journalReversal | journal transaction {} successfully reversed Success code: {} Response Message Body: {}",
                            transactionId, journalResponse.getStatusCode(), journalResponse.getBody());
                }
                retryCount++;
            }
        } catch (Exception exception) {
            log.error("An error occurred while trying to reverse transaction: Exception details: {}", exception.getLocalizedMessage());
        }
    }

    private JsonNode getJsonNode(ResponseEntity<String> customerJournalDtoResponse) {
        JsonNode journalResponseNode;
        try {
            journalResponseNode = objectMapper.readTree(customerJournalDtoResponse.getBody());
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }
        return journalResponseNode;
    }

    private String getCustomerJournalString(Object customerJournal) {
        String customerJournalRequestString = "";
        try {
            customerJournalRequestString = objectMapper.writeValueAsString(customerJournal);
        } catch (JsonProcessingException exception) {
            log.error("Exception occurred while converting customerJournalDto Object to a json string" + exception.getMessage());
        }
        return customerJournalRequestString;
    }

    @SneakyThrows
    private boolean isEquityContributionFunded(LoanRequestModel loanRequest) {
        try {
            String accessToken = CommonUtil.getCurrentUserToken();
            ResponseEntity<AccountRetrieverResponseDto> accountdetails;
            //String disbursementAccount = loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.CUSTOMER_REPAYMENT_ACCOUNT) ? loanRequest.getDisburseAcct() : loanRequest.getAcctNo();
            String disbursementAccount = loanRequest.getAcctNo();

            accountdetails = accountRetrieverClient.fetchAccountDetails(disbursementAccount, prependBearerToAccessToken(accessToken));

            BigDecimal equityAmount = BigDecimal.valueOf(loanRequest.getEquityContribution().doubleValue()).setScale(DECIMAL_RESOLUTION, RoundingMode.HALF_UP);//loanRequest.getPrincipal().multiply(new BigDecimal(loanRequest.getEquityContribution()).divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));

            if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null ||
                    accountdetails.getBody().getValue().getAvailableBalance() == null) {
                throw new UnProcessableEntityException("Exception occurred while processing the account balance. Account response is missing account balance attribute");
            }
            //validate if account has sufficient funds
            if (accountdetails.getBody().getValue().getAvailableBalance().compareTo(equityAmount) < 0) {
                String msg = String.format("Insufficient balance. Equity contribution amount of %s. %s must be available in the customer primary account: %s to complete this transaction", loanRequest.getCurrency(), equityAmount, loanRequest.getAcctNo());
                log.info("LoanDisbursementService | validateEquityContributionAmount | MSG: {}", msg);
                throw new NotFoundException(msg);
            }
            return true;
        } catch (Exception e) {
            log.error("LoanDisbursementService | validateEquityContributionAmount | Exception: {}", e.getLocalizedMessage());
            throw new InternalErrorException("An error occurred while validating if equityContribution is funded. "+e.getLocalizedMessage());
        }
    }
    //sb - equityContribution
    /**
     * validate the type of disbursement:
     * 1. TO CUSTOMER PRIMARY ACCOUNT
     * {
     *  check if primary account is funded with equity contribution.
     *  If Ok, disburse the full principle amount to the customer primary account
     * }
     *
     * 2. OTHER CUSTOMER ACCOUNT
     *  Validate customer pri. A/C for equity contribution
     *  DR loanAccount with principle amount & CR customer pri. A/C
     *
     *  DR customer pri. A/C with principle + equity
     *  CR Disbursement A/C with principle + equity
     */
    private JournalResponseStatus transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(LoanRequestModel loanRequest, List<TransactionJournalDto.CreditEntries> primaryCreditEntries, List<TransactionJournalDto.DebitEntries> primaryDebitEntries, Collection<EquityContributionModel> equityContributionModels) {
        log.info("LoanDisbursementService | transferEquityContributionAmount |  initiating equity contribution deductions for loan request id [{}] ", loanRequest.getRequestId());
        JournalResponseStatus journalResponse = null;
        Optional<EquityContributionModel> equity = equityContributionRepository.findEquityByRequestId(loanRequest.getRequestId());
        if ((loanRequest.getEquityContribution() != null && loanRequest.getEquityContribution().intValue() > 0) && (equity.isEmpty() || !equity.get().isTransactionSuccess())
            //&& isDisbursementToOtherCustomerAccount(loanRequest)
        ) {
            try {
                BigDecimal equityAmount = BigDecimal.valueOf(loanRequest.getEquityContribution().doubleValue());//loanRequest.getPrincipal().multiply(new BigDecimal(loanRequest.getEquityContribution()).divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));
                log.info("LoanDisbursementService | transferEquityContributionAmount | equityAmount: {}", equityAmount);

                BigDecimal totalDisbursementAmount = equityAmount.add(loanRequest.getPrincipal());
                TransactionJournalDto.CreditEntries creditEntry = TransactionJournalDto.CreditEntries.builder()
                        .creditAmount(roundBigDecimalAmount(totalDisbursementAmount))
                        .creditNarration(String.format("%s - Equity contribution -  Loan: %s - Loan Ref: %s", AccountEventEnum.Disbursement, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                        .creditAccountNumber(loanRequest.getOtherAcctNo())
                        .build();

                TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                        .debitAmount(roundBigDecimalAmount(totalDisbursementAmount))
                        .debitNarration(String.format("%s - Equity contribution -  Loan: %s - Loan Ref: %s", AccountEventEnum.Disbursement, loanRequest.getProductName(), loanRequest.getLoanAccount()))
                        .debitAccountNumber(loanRequest.getAcctNo())
                        .build();
                primaryCreditEntries.add(creditEntry);
                primaryDebitEntries.add(debitEntry);
                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loanRequest.getCreatedBy())
                        .approvedBy(loanRequest.getReviewedBy())
                        .transactionCategory(TRANSACTION_CATEGORY)
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                        .approvedByBranchCode(loanRequest.getReviewerBranch()) // need to change this
                        .thirdPartySource(SYSTEM_NAME)
                        .initiatedDate(getUTCDateTimeStamp())
                        .currencyCode(loanRequest.getCurrency())
                        .approvedDate(getUTCDateTimeStamp())
                        .valueDate(getUTCDateTimeStamp())
                        .loanContractId(loanRequest.getLoanAccount())
                        .isFuture(false)
                        .isCrossCurrency(false)
                        .creditEntries(primaryCreditEntries)
                        .debitEntries(primaryDebitEntries)
                        .build();

                log.info("LoanDisbursementService | transferEquityContributionAmount | customerJournalDto: {}",objectMapper.writeValueAsString(transactionJournalDto));

                journalResponse = postJournalEntry(transactionJournalDto);
                // logs the transaction in equity_contribution table
                EquityContributionModel equityContributionModel = new EquityContributionModel();
                equityContributionModel.setRequestId(loanRequest.getRequestId());
                equityContributionModel.setJournal_request_body(getCustomerJournalString(transactionJournalDto));
                equityContributionModel.setJournal_response_body(journalResponse.getJournal_response_body());
                equityContributionModel.setDateCreated(LocalDateTime.now());
                equityContributionModel.setCreatedBy(SYSTEM_NAME);
                equityContributionModel.setCreatedById(loanRequest.getReviewedById());
                equityContributionModel.setTransactionSuccess(journalResponse.is_posting_success());
                equityContributionModel.setTransactionReversed(false);
                equityContributionModels.add(equityContributionModel);
                log.info("LoanDisbursementService | transferEquityContributionAmount | Equity Contribution Amount: {} | Principle Loan Amount: {} | Total Amount '{}' deducted successfully from customer's primary account '{}' and Credited to account '{}'.", equityAmount.setScale(2, RoundingMode.CEILING),
                        totalDisbursementAmount.subtract(equityAmount).setScale(2, RoundingMode.CEILING),
                        totalDisbursementAmount.setScale(2, RoundingMode.CEILING),loanRequest.getAcctNo(),loanRequest.getOtherAcctNo());

            } catch (Exception exception) {
                log.error("Exception occurred: Exception details " + exception.getLocalizedMessage());
                throw new InternalErrorException(exception.getLocalizedMessage());
            }
        }
        return journalResponse;
    }
    private static LocalDate getLocalDate(Timestamp timestamp){

        return timestamp == null ? null : timestamp.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }


    public JournalResponseStatus disburseLoanToCustomer(LoanModel loanModel, TransactionJournalDto transactionJournalDto ) {
        try {
            JournalResponseStatus  journalStatusResponse = postJournalEntry(transactionJournalDto);

            // Save/update LoanTranchModel with disbursement details
            List<LoanTranchModel> tranches = loanTranchRepository.findAllByLoanId(loanModel.getLoanId());
            
            if (tranches != null && !tranches.isEmpty()) {
                // Update existing tranches
                String journalRequestJson = objectMapper.writeValueAsString(transactionJournalDto);
                String journalResponseJson = journalStatusResponse != null ? journalStatusResponse.getJournal_response_body() : null;
                
                tranches.forEach(tranch -> {
                    tranch.setJournal_request_body(journalRequestJson);
                    tranch.setJournal_response_body(journalResponseJson);
                    tranch.setDisbursementStatus(journalStatusResponse != null && journalStatusResponse.is_posting_success() 
                            ? DisbursementStatusEnum.DISBURSED 
                            : DisbursementStatusEnum.PENDING);
                    tranch.setDisbursed(journalStatusResponse != null && journalStatusResponse.is_posting_success());
                    tranch.setDisbursedDate(LocalDateTime.now());
                    tranch.setTranchStatus(LoanStatus.DISBURSED);
                    loanTranchRepository.save(tranch);
                });
                
                log.info("Updated {} tranch(es) for loan ID: {} with disbursement status: {}", 
                        tranches.size(), loanModel.getLoanId(), 
                        journalStatusResponse != null && journalStatusResponse.is_posting_success() ? "DISBURSED" : "PENDING");
            } else {
                // Create default tranch if none exists
                LoanTranchModel defaultTranch = new LoanTranchModel();
                defaultTranch.setLoanId(loanModel.getLoanId());
                defaultTranch.setRequestId(loanModel.getRequestId());
                defaultTranch.setTranchId(1);
                defaultTranch.setPercentage(BigDecimal.valueOf(100));
                defaultTranch.setAmount(loanModel.getPrincipal());
                defaultTranch.setDisburseMethod(loanModel.getDisburseMethod());
                defaultTranch.setScheduledDisbursementDate(LocalDateTime.now());
                defaultTranch.setDisbursedDate(LocalDateTime.now());
                defaultTranch.setTranchStatus(LoanStatus.DISBURSED);
                defaultTranch.setDisbursementStatus(journalStatusResponse != null && journalStatusResponse.is_posting_success() 
                        ? DisbursementStatusEnum.DISBURSED 
                        : DisbursementStatusEnum.PENDING);
                defaultTranch.setApplicableTranchMethod(loanModel.getApplicableTranchMethod());
                // defaultTranch.setTranchFrequency(loanModel.getTranchFrequency());
                // defaultTranch.setTranchTenorValue(loanModel.getTranchTenorValue());
                // defaultTranch.setTranchTenorPeriod(loanModel.getTranchTenorPeriod());
                // defaultTranch.setCustomTranchIntervalValue(loanModel.getCustomTranchIntervalValue());
                // defaultTranch.setCustomTranchIntervalPeriod(loanModel.getCustomTranchIntervalPeriod());
                defaultTranch.setCreatedById(loanModel.getCreatedById());
                defaultTranch.setCreatedBy(loanModel.getCreatedBy());
                defaultTranch.setDateCreated(LocalDateTime.now());
                defaultTranch.setJournal_request_body(objectMapper.writeValueAsString(transactionJournalDto));
                defaultTranch.setJournal_response_body(journalStatusResponse != null ? journalStatusResponse.getJournal_response_body() : null);
                defaultTranch.setDisbursed(journalStatusResponse != null && journalStatusResponse.is_posting_success());
                
                loanTranchRepository.save(defaultTranch);
                
                log.info("Created default tranch for loan ID: {} with disbursement status: {}", 
                        loanModel.getLoanId(), 
                        journalStatusResponse != null && journalStatusResponse.is_posting_success() ? "DISBURSED" : "PENDING");
            }

            return journalStatusResponse;
        } catch (Exception e) {
            log.error("An error occurred while disbursing loan to customer: Exception details: {}", e.getLocalizedMessage());
            return null;
        }
    }


    private void applyAllocatedChargeAndTaxFromSnapshot(
            LoanRequestModel loanRequest,
            LoanTranchModel tranche,
            String recipientAccountNumber,
            List<ChargeResponseDto> persistedChargesForRequest,
            List<TransactionJournalDto.CreditEntries> chargeCreditEntries,
            List<TransactionJournalDto.DebitEntries> chargeDebitEntries,
            List<TransactionJournalDto.CreditEntries> taxCreditEntries,
            List<TransactionJournalDto.DebitEntries> taxDebitEntries,
            Collection<ChargeAndTaxModel> chargeAndTaxModels
    ) {
        List<TrancheChargeTaxAllocationSnapshot> snapshots = readChargeTaxSnapshot(tranche);
        if (snapshots.isEmpty()) {
            return;
        }

        String accessToken = CommonUtil.getCurrentUserToken();

        for (TrancheChargeTaxAllocationSnapshot snapshot : snapshots) {
            ChargeResponseDto charge = persistedChargesForRequest.stream()
                    .filter(c -> c.getChargeId() != null && c.getChargeId().equals(snapshot.getChargeId()))
                    .findFirst()
                    .orElse(null);

            if (charge == null) {
                continue;
            }

            if (snapshot.getAllocatedChargeAmount() != null
                    && snapshot.getAllocatedChargeAmount().compareTo(BigDecimal.ZERO) > 0) {

                ImpactedLedgerDto ledger = extractAccountLedger(charge.getImpactedLedgers());
                if (ledger != null && ledger.getLedgerCode() != null) {
                    String revenueLedger = ledger.getLedgerCode();

                    TransactionJournalDto.CreditEntries chargeCreditEntry =
                            TransactionJournalDto.CreditEntries.builder()
                                    .creditAmount(roundBigDecimalAmount(snapshot.getAllocatedChargeAmount()))
                                    .creditNarration(String.format(
                                            "Tranch Disbursement - %s - Loan Ref: %s - Tranche %s",
                                            snapshot.getChargeName(),
                                            loanRequest.getLoanAccount(),
                                            tranche.getTranchId()
                                    ))
                                    .creditAccountNumber(revenueLedger)
                                    .build();

                    TransactionJournalDto.DebitEntries chargeDebitEntry =
                            TransactionJournalDto.DebitEntries.builder()
                                    .debitAmount(roundBigDecimalAmount(snapshot.getAllocatedChargeAmount()))
                                    .debitNarration(String.format(
                                            "Tranch Disbursement - %s deduction - Loan Ref: %s - Tranche %s",
                                            snapshot.getChargeName(),
                                            loanRequest.getLoanAccount(),
                                            tranche.getTranchId()
                                    ))
                                    .debitAccountNumber(recipientAccountNumber)
                                    .build();

                    chargeCreditEntries.add(chargeCreditEntry);
                    chargeDebitEntries.add(chargeDebitEntry);

                    ChargeAndTaxModel chargeModel = createChargeObjectAppendToCollections(
                            LoanDetailDto.builder()
                                    .createdById(loanRequest.getCreatedById())
                                    .loanAccount(loanRequest.getLoanAccount())
                                    .loanProductName(loanRequest.getProductName())
                                    .build(),
                            tranche,
                            charge,
                            snapshot.getAllocatedChargeAmount()
                    );
                    chargeAndTaxModels.add(chargeModel);

                    if (charge.getChargeApplicableTaxArray() != null) {
                        List<AllocatedTaxEntry> allocatedTaxEntries = buildAllocatedTaxEntriesFromSnapshot(
                                charge.getChargeApplicableTaxArray(),
                                snapshot.getAllocatedChargeAmount(),
                                snapshot.getAllocatedTaxAmount(),
                                accessToken
                        );

                        for (AllocatedTaxEntry allocatedTaxEntry : allocatedTaxEntries) {
                            Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> taxLedger = CommonUtil
                                    .getTaxLedgerCode(allocatedTaxEntry.taxResponseBodyDto().getData().getTax_impacted_ledgers());

                            if (taxLedger.isPresent() && allocatedTaxEntry.amount().compareTo(BigDecimal.ZERO) > 0) {
                                TransactionJournalDto.CreditEntries taxCreditEntry =
                                        TransactionJournalDto.CreditEntries.builder()
                                                .creditAmount(roundBigDecimalAmount(allocatedTaxEntry.amount()))
                                                .creditNarration(String.format(
                                                        "Tranch Disbursement - %s tax - Loan Ref: %s - Tranche %s",
                                                        allocatedTaxEntry.taxName(),
                                                        loanRequest.getLoanAccount(),
                                                        tranche.getTranchId()
                                                ))
                                                .creditAccountNumber(taxLedger.get().getLedger_code())
                                                .build();

                                TransactionJournalDto.DebitEntries taxDebitEntry =
                                        TransactionJournalDto.DebitEntries.builder()
                                                .debitAmount(roundBigDecimalAmount(allocatedTaxEntry.amount()))
                                                .debitNarration(String.format(
                                                        "Tranch Disbursement - %s tax deduction - Loan Ref: %s - Tranche %s",
                                                        allocatedTaxEntry.taxName(),
                                                        loanRequest.getLoanAccount(),
                                                        tranche.getTranchId()
                                                ))
                                                .debitAccountNumber(revenueLedger)
                                                .build();

                                taxCreditEntries.add(taxCreditEntry);
                                taxDebitEntries.add(taxDebitEntry);

                                ChargeAndTaxModel taxModel = createTaxObjectAppendToCollections(
                                        LoanDetailDto.builder()
                                                .createdById(loanRequest.getCreatedById())
                                                .loanAccount(loanRequest.getLoanAccount())
                                                .loanProductName(loanRequest.getProductName())
                                                .build(),
                                        tranche,
                                        allocatedTaxEntry.taxResponseBodyDto(),
                                        allocatedTaxEntry.amount()
                                );
                                chargeAndTaxModels.add(taxModel);
                            }
                        }
                    }
                }
            }
        }
    }

    private List<TrancheChargeTaxAllocationSnapshot> readChargeTaxSnapshot(LoanTranchModel tranche) {
        try {
            if (tranche.getChargeTaxAllocationBody() == null || tranche.getChargeTaxAllocationBody().isBlank()) {
                return new ArrayList<>();
            }
            return objectMapper.readValue(
                    tranche.getChargeTaxAllocationBody(),
                    new TypeReference<List<TrancheChargeTaxAllocationSnapshot>>() {}
            );
        } catch (Exception e) {
            throw new InternalErrorException("Unable to read tranche charge/tax allocation snapshot: " + e.getMessage());
        }
    }

    private boolean isEligibleForDisbursement(
            LoanRequestModel loanRequest,
            LoanTranchModel tranche,
            LocalDate businessDate
    ) {
        if (DisbursementMethodEnum.ON_APPROVAL.equals(loanRequest.getDisburseMethod())) {
            return tranche.getTranchId() != null && tranche.getTranchId() == 1;
        }

        if (DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE.equals(loanRequest.getDisburseMethod())) {
            return tranche.getScheduledDisbursementDate() != null
                    && !tranche.getScheduledDisbursementDate().toLocalDate().isAfter(businessDate);
        }

        return LoanStatus.APPROVED.equals(tranche.getTranchStatus());
    }

    private List<AllocatedTaxEntry> buildAllocatedTaxEntriesFromSnapshot(
            List<ChargeApplicableTaxDto> applicableTaxes,
            BigDecimal allocatedChargeAmount,
            BigDecimal allocatedTaxAmount,
            String accessToken
    ) {
        if (applicableTaxes == null || applicableTaxes.isEmpty()
                || allocatedTaxAmount == null || allocatedTaxAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return new ArrayList<>();
        }

        List<AllocatedTaxEntrySeed> seeds = new ArrayList<>();
        BigDecimal totalComputedTax = BigDecimal.ZERO;

        for (ChargeApplicableTaxDto applicableTax : applicableTaxes) {
            if (applicableTax == null || applicableTax.getTaxId() == null) {
                continue;
            }

            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(
                    applicableTax.getTaxId().toString(),
                    prependBearerToAccessToken(accessToken)
            );

            if (taxResponseBodyDto == null
                    || taxResponseBodyDto.getData() == null
                    || taxResponseBodyDto.getData().getTax_values() == null) {
                continue;
            }

            BigDecimal computedAmount = calculateTotalPayableTaxChargeOnLoan(
                    taxResponseBodyDto.getData().getTax_values(),
                    allocatedChargeAmount
            );

            seeds.add(new AllocatedTaxEntrySeed(
                    applicableTax.getTaxName(),
                    taxResponseBodyDto,
                    computedAmount
            ));
            totalComputedTax = totalComputedTax.add(computedAmount);
        }

        if (seeds.isEmpty()) {
            return new ArrayList<>();
        }

        List<AllocatedTaxEntry> allocatedEntries = new ArrayList<>();
        BigDecimal runningAllocatedTax = BigDecimal.ZERO;

        for (int i = 0; i < seeds.size(); i++) {
            AllocatedTaxEntrySeed seed = seeds.get(i);
            BigDecimal allocatedAmount;

            if (i == seeds.size() - 1) {
                allocatedAmount = allocatedTaxAmount.subtract(runningAllocatedTax);
            } else if (totalComputedTax.compareTo(BigDecimal.ZERO) > 0) {
                allocatedAmount = allocatedTaxAmount
                        .multiply(seed.computedAmount())
                        .divide(totalComputedTax, 2, RoundingMode.HALF_UP);
            } else {
                allocatedAmount = BigDecimal.ZERO;
            }

            allocatedAmount = allocatedAmount.max(BigDecimal.ZERO);
            runningAllocatedTax = runningAllocatedTax.add(allocatedAmount);
            allocatedEntries.add(new AllocatedTaxEntry(seed.taxName(), seed.taxResponseBodyDto(), allocatedAmount));
        }

        return allocatedEntries;
    }

    @Data
    private static class TrancheChargeTaxAllocationSnapshot {
        private UUID chargeId;
        private String chargeName;
        private Integer tranchId;
        private BigDecimal trancheAmount;
        private BigDecimal allocatedChargeAmount;
        private BigDecimal allocatedTaxAmount;
        private BigDecimal totalAllocatedAmount;
    }

    private record AllocatedTaxEntry(String taxName, TaxResponseBodyDto taxResponseBodyDto, BigDecimal amount) {
    }

    private record AllocatedTaxEntrySeed(String taxName, TaxResponseBodyDto taxResponseBodyDto, BigDecimal computedAmount) {
    }

}
