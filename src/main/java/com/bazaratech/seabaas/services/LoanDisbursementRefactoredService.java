package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.journal.TransactionJournalCreatorClient;
import com.bazaratech.seabaas.client.journal.JournalTransactionReversalClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.transactions.AccountTransactionsRetriever;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.ChargeApplicableTaxDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.request.ImpactedLedgerDto;
import com.bazaratech.seabaas.dto.request.JournalTransactionReversalDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.model.lms.*;
import com.bazaratech.seabaas.model.lms.ChargeAndTaxModel;
import com.bazaratech.seabaas.model.lms.ChargeModel;
import com.bazaratech.seabaas.model.lms.EquityContributionModel;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.lms.LoanRequestModel;
import com.bazaratech.seabaas.model.lms.LoanRestructuring;
import com.bazaratech.seabaas.model.lms.LoanTranchModel;
import com.bazaratech.seabaas.repository.lms.*;
import com.bazaratech.seabaas.repository.lms.AdditionalFacilityDetailsRepo;
import com.bazaratech.seabaas.repository.lms.ChargeModelRepository;
import com.bazaratech.seabaas.repository.lms.ChargesAndTaxesRepository;
import com.bazaratech.seabaas.repository.lms.ConsumedPortfolioRepo;
import com.bazaratech.seabaas.repository.lms.EquityContributionRepository;
import com.bazaratech.seabaas.repository.lms.LoanAssetRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.LoanRequestRepository;
import com.bazaratech.seabaas.repository.lms.LoanRestructuringRepository;
import com.bazaratech.seabaas.repository.lms.LoanTranchRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.apache.commons.lang3.StringUtils;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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
//@Slf4j
@RequiredArgsConstructor
public class LoanDisbursementRefactoredService {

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
    private final JournalPostingRepository journalPostingRepository;
    @Value("${client.integrations.transaction-status-query-uri}")
    private String getStatusByRequestId;
    @Value("${client.integrations.transaction-enquiries-endpoint}")
    private String transactionBaseUrl;
    @Autowired
    private LoggerUtil log;

    public void disburseLoanToCustomer(LoanRequestModel loanRequest, Collection<LoanTranchModel> tranches, Map<String, String> loanMap,
                                       AuditMetaInfoDto auditMetaInfoDto) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        AccountEventEnum eventName = AccountEventEnum.Disbursement;

        Collection<LoanTranchModel> updatedTranchModels = new HashSet<>();

        List<TransactionJournalDto.CreditEntries> principleDisbursementCreditEntries = new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> principleDisbursementDebitEntries =  new ArrayList<>();
        List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries =  new ArrayList<>();
        List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries = new ArrayList<>();
        Collection<ChargeAndTaxModel> chargeAndTaxModels = new HashSet<>();
        Collection<EquityContributionModel> equityContributionModels = new HashSet<>();;
        Optional<JournalPostingModel> journalPostingModelOptional;
        JournalResponseStatus journalStatusResponse;

        List<String> successfulJournalTransactionIds = new LinkedList<>();
        boolean isEquityContributionSufficientlyFunded = false;
        BigDecimal approvedPrincipleAmount = loanRequest.getPrincipal();
        String disbursementType = (loanRequest.isTranchedDisbursementEnabled() ? "Tranch Disbursement" : "Principal Disbursement");
        try {

            if (loanRequest.isCreditLine()) {
                persistLoanUpdates(loanRequest, tranches,
                        loanMap, auditMetaInfoDto, updatedTranchModels, null,
                        null, equityContributionModels, chargeAndTaxModels);
            }
            else if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                    (tranches == null || tranches.isEmpty())) {
                log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer |  No tranches to disburse found on this tranched loan request [{}]. " +
                        "Updating the loan's Status & ApplicationStage to 'APPROVED'", loanRequest.getRequestId());
                updateLoanRequestAndCreateLoanRecord(loanRequest, tranches, auditMetaInfoDto, loanMap);
                return;
            } else {
                log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer |  initiating tranches loanRequest disbursement for loanRequest id [{}] ", loanRequest.getLoanId());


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

                if ((LoanRequestType.RESTRUCTURING.equals(loanRequest.getLoanRequestType()) ||
                        LoanRequestType.MODIFICATION.equals(loanRequest.getLoanRequestType()))
                        && loanRequest.getDisburseAmount() != null) {
                    approvedPrincipleAmount = loanRequest.getDisburseAmount();
                }

                if (loanRequest.getStatus() != null && loanRequest.getStatus().equals(LoanStatus.APPROVED) && productResponseDto != null && productResponseDto.getResponseData() != null && productResponseDto.getResponseData().getProductEligibilityCriteria() != null
                        && productResponseDto.getResponseData().getProductEligibilityCriteria().isRequireEquityContrib()) {
                    loanRequest.setEquityContributionRequired(true);
                    isEquityContributionSufficientlyFunded = isEquityContributionFunded(loanRequest);
                }

                BigDecimal finalApprovedPrincipleAmount = approvedPrincipleAmount;
                tranches.stream()
                        .filter(tranchRequest -> (loanRequest.getStatus().equals(LoanStatus.APPROVED) || loanRequest.getStatus().equals(LoanStatus.DISBURSED) || LoanStatus.APPROVED.equals(tranchRequest.getTranchStatus())) && DisbursementStatusEnum.PENDING.equals(tranchRequest.getDisbursementStatus()))
                        .filter(tranchRequest -> (loanRequest.getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL) && tranchRequest.getTranchId() == 1) ||
                                ((tranchRequest.getScheduledDisbursementDate() != null && LocalDate.now().isAfter(tranchRequest.getScheduledDisbursementDate().toLocalDate())) ||
                                        (tranchRequest.getScheduledDisbursementDate() != null && tranchRequest.getScheduledDisbursementDate().toLocalDate().isEqual(LocalDate.now())))
                                || (LoanStatus.APPROVED.equals(tranchRequest.getTranchStatus())))
                        .forEach(tranchRequest -> {

                            String recipientAccountNumber = loanDetailDto.getIsDisbursementToOtherAccount() ? loanRequest.getOtherAcctNo() : loanRequest.getDisburseAcct();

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

                            tranchRequest.setCreatedById(userProfile.getId());
                            tranchRequest.setCreatedBy(getUsername(userProfile));
                            tranchRequest.setDateCreated(LocalDateTime.now());
                            updatedTranchModels.add(tranchRequest);

                            // Ensures that fees & taxes that apply at loan disbursement stage, are only applied once - during the initial disbursement of funds into customer's account.
                            if (tranchRequest.getTranchId() == 1) {
                                // calculate and apply upfront charge deductions on loanRequest
                                applyUpfrontChargeDeductionsOnLoanDisbursed(loanDetailDto, tranchRequest, finalApprovedPrincipleAmount, productResponseDto, eventName, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, chargeAndTaxModels);
                                // calculate and apply upfront tax deductions on loanRequest
                                applyUpfrontTaxDeductionsOnLoanDisbursed(loanDetailDto, tranchRequest, finalApprovedPrincipleAmount, productResponseDto, eventName, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, chargeAndTaxModels);
                            }
                        });

                if (!updatedTranchModels.isEmpty()) {

                    String txnValueDate = getUTCDateTimeStamp();

//                    if(InterestValueEffectiveDateEnum.SCHEDULED_DATE.equals(loanRequest.getInterestValueEffectiveDate()) &&
//                            loanRequest.getInterestValueScheduledDate() != null) {
//                        txnValueDate = getUTCDateTimeStamp(loanRequest.getInterestValueScheduledDate());
//                    }

                    journalPostingModelOptional = journalPostingRepository
                            .findByLoanAccountAndTransactionTypeAndPaymentStatus(loanRequest.getLoanAccount(),
                                    AccountEventEnum.PrincipalRepayment.name(), "FAILED");

                    if (journalPostingModelOptional.isPresent()) {
                        JournalPostingModel journalPostingModel = journalPostingModelOptional.get();
                        // Check status
                        ResponseEntity<String> response = getActualStatus(journalPostingModel.getRequestId());
                        SingleInquiryResp.Value singleInquiryResp = handleStatusCheckResponse(response, journalPostingModel);

                        if (singleInquiryResp != null && singleInquiryResp.getTransactionId() != null) {
                            // Transaction found, add to successful transactions
                            successfulJournalTransactionIds.add(singleInquiryResp.getTransactionId());

                            // Create a successful journal response based on the found transaction
                            journalStatusResponse = JournalResponseStatus.builder()
                                    .is_posting_success(true)
                                    .transactionId(singleInquiryResp.getTransactionId())
                                    .build();
//                            saveJournalPostingRequest();
                            String customerJournalRequestString = objectMapper.writeValueAsString(journalPostingModel.getRequestDescription());

                            // Continue with charges and taxes check
                            if (!chargeAndTaxCreditEntries.isEmpty() && !chargeAndTaxDebitEntries.isEmpty()) {
                                journalPostingModelOptional = journalPostingRepository
                                        .findByLoanAccountAndTransactionTypeAndPaymentStatus(loanRequest.getLoanAccount(), AccountEventEnum.ChargesAndTaxes.name(), "FAILED");

                                if (journalPostingModelOptional.isPresent()) {
                                    JournalPostingModel chargesJournalModel = journalPostingModelOptional.get();
                                    // Check status
                                    ResponseEntity<String> chargesResponse = getActualStatus(chargesJournalModel.getRequestId());
                                    SingleInquiryResp.Value chargesSingleInquiryResp = handleStatusCheckResponse(chargesResponse, chargesJournalModel);

                                    if (chargesSingleInquiryResp != null && chargesSingleInquiryResp.getTransactionId() != null) {
                                        successfulJournalTransactionIds.add(chargesSingleInquiryResp.getTransactionId());

                                        // Update journal response for charges
                                        journalStatusResponse = JournalResponseStatus.builder()
                                                .is_posting_success(true)
                                                .build();
                                        journalStatusResponse.setTransactionId(chargesSingleInquiryResp.getTransactionId());
                                    } else {
                                        log.info("No transaction found for charges request id: " + chargesJournalModel.getRequestId() + ". Posting new charges journal.");
                                        // Post new charges journal
                                        postNewChargesJournal(loanRequest, txnValueDate, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, successfulJournalTransactionIds);
                                    }
                                } else {
                                    // No existing charges journal, post a new one
                                    postNewChargesJournal(loanRequest, txnValueDate, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, successfulJournalTransactionIds);
                                }
                            }

                            // Process equity contribution if needed
                            if (isEquityContributionSufficientlyFunded && loanRequest.isEquityContributionRequired() &&
                                    (loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER) ||
                                            loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.SUSPENSE_ACCOUNT))) {

                                log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer | TRANSFER THE PRINCIPAL LOAN AMOUNT TO CUSTOMER'S OTHER ACCOUNT");
                                journalStatusResponse = transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(
                                        loanRequest, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, equityContributionModels);
                                successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
                            }

                            // Now check final journal response before persisting
                            if (journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
                                try {
                                    persistLoanUpdates(loanRequest, tranches,
                                            loanMap, auditMetaInfoDto, updatedTranchModels, journalStatusResponse,
                                            customerJournalRequestString, equityContributionModels, chargeAndTaxModels);
                                } catch (Exception exception) {
                                    handlePersistenceException(exception, successfulJournalTransactionIds, loanRequest,
                                            journalStatusResponse, customerJournalRequestString, journalPostingModel.getTransactionType());
                                }
                            } else {
                                handleJournalPostingFailure(loanRequest, journalStatusResponse);
                            }
                        } else {
                            log.info("No transaction found for this request id: " + journalPostingModel.getRequestId() + ". Posting new journal entry.");
                            // No transaction found, post a new journal entry
                            postNewPrincipalJournalProcess(loanRequest, txnValueDate, principleDisbursementCreditEntries, principleDisbursementDebitEntries,
                                    chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, successfulJournalTransactionIds,
                                    isEquityContributionSufficientlyFunded, equityContributionModels, chargeAndTaxModels,
                                    tranches, loanMap, auditMetaInfoDto, updatedTranchModels);
                        }
                    } else {
                        // No existing journal posting model, post a new journal entry
                        postNewPrincipalJournalProcess(loanRequest, txnValueDate, principleDisbursementCreditEntries, principleDisbursementDebitEntries,
                                chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, successfulJournalTransactionIds,
                                isEquityContributionSufficientlyFunded, equityContributionModels, chargeAndTaxModels,
                                tranches, loanMap, auditMetaInfoDto, updatedTranchModels);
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

    private void postNewPrincipalJournalProcess(LoanRequestModel loanRequest, String txnValueDate,
                                         List<TransactionJournalDto.CreditEntries> principleDisbursementCreditEntries,
                                         List<TransactionJournalDto.DebitEntries> principleDisbursementDebitEntries,
                                         List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
                                         List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries,
                                         List<String> successfulJournalTransactionIds,
                                         boolean isEquityContributionSufficientlyFunded,
                                         Collection<EquityContributionModel> equityContributionModels,
                                         Collection<ChargeAndTaxModel> chargeAndTaxModels,
                                         Collection<LoanTranchModel> tranches,
                                         Map<String, String> loanMap,
                                         AuditMetaInfoDto auditMetaInfoDto,
                                         Collection<LoanTranchModel> updatedTranchModels) throws JsonProcessingException {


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
        JournalResponseStatus journalStatusResponse = postJournalEntry(transactionJournalDto);
        successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());

        if (journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
            log.info("LoanDisbursementService | DisburseLoanToCustomer | Principal journal posted successfully with transaction ID: {}",
                    journalStatusResponse.getTransactionId());
            successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
            // Save request and response to table
            saveJournalPostingRequest(transactionJournalDto, journalStatusResponse,
                    AccountEventEnum.PrincipalRepayment.name(), null);

            // Process charges and taxes if needed
            JournalPostingModel journalPostingModel = null;
            if (!chargeAndTaxCreditEntries.isEmpty() && !chargeAndTaxDebitEntries.isEmpty()) {
                Optional<JournalPostingModel> journalPostingModelOptional = journalPostingRepository
                        .findByLoanAccountAndTransactionTypeAndPaymentStatus(loanRequest.getLoanAccount(),
                                AccountEventEnum.ChargesAndTaxes.name(), "FAILED");

                if (journalPostingModelOptional.isPresent()) {
                    journalPostingModel = journalPostingModelOptional.get();
                    // Check status
                    ResponseEntity<String> response = getActualStatus(journalPostingModel.getRequestId());
                    SingleInquiryResp.Value singleInquiryResp = handleStatusCheckResponse(response, journalPostingModel);

                    if (singleInquiryResp != null && singleInquiryResp.getTransactionId() != null) {
                        successfulJournalTransactionIds.add(singleInquiryResp.getTransactionId());
                        journalStatusResponse = JournalResponseStatus.builder()
                                .is_posting_success(true)
                                .build();
                    } else {
                        log.info("No transaction found for charges request id: " + journalPostingModel.getRequestId() + ". Posting new charges journal.");
                        postNewChargesJournal(loanRequest, txnValueDate, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, successfulJournalTransactionIds);
                    }
                } else {
                    postNewChargesJournal(loanRequest, txnValueDate, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, successfulJournalTransactionIds);
                }
            }

            // Process equity contribution if needed
            if (isEquityContributionSufficientlyFunded
                    && loanRequest.isEquityContributionRequired() && (loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER) ||
                    loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.SUSPENSE_ACCOUNT))) {
                log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer | TRANSFER THE PRINCIPAL LOAN AMOUNT TO CUSTOMER'S OTHER ACCOUNT");
                journalStatusResponse = transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(loanRequest, chargeAndTaxCreditEntries, chargeAndTaxDebitEntries, equityContributionModels);
                successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
            }

            // Final check before persisting
            if (journalStatusResponse != null && journalStatusResponse.is_posting_success()) {
                try {
                    persistLoanUpdates(loanRequest, tranches,
                            loanMap, auditMetaInfoDto, updatedTranchModels, journalStatusResponse,
                            customerJournalRequestString, equityContributionModels, chargeAndTaxModels);
                } catch (Exception exception) {
                    assert journalPostingModel != null;
                    handlePersistenceException(exception, successfulJournalTransactionIds, loanRequest,
                            journalStatusResponse, customerJournalRequestString, journalPostingModel.getTransactionType());
                }
            } else {
                handleJournalPostingFailure(loanRequest, journalStatusResponse);
            }
        } else {
            handleJournalPostingFailure(loanRequest, journalStatusResponse);
        }
    }
    private void postNewChargesJournal(LoanRequestModel loanRequest, String txnValueDate,
                                       List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
                                       List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries,
                                       List<String> successfulJournalTransactionIds) throws JsonProcessingException {


        TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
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
                .creditEntries(chargeAndTaxCreditEntries)
                .debitEntries(chargeAndTaxDebitEntries)
                .daoCode(loanRequest.getRelationshipOfficerCode())
                .build();

        JournalResponseStatus journalStatusResponse = postJournalEntry(transactionJournalDto);
        successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
        // Save request and response to table
        saveJournalPostingRequest(transactionJournalDto, journalStatusResponse,
                AccountEventEnum.ChargesAndTaxes.name(), null);
    }


    // Helper method to handle persistence exceptions
    private void handlePersistenceException(Exception exception, List<String> successfulJournalTransactionIds, LoanRequestModel loanRequest,
                                            JournalResponseStatus journalResponseStatus,
                                            String customerJournalRequestString, String transactionType) throws JsonProcessingException {

        TransactionJournalDto dto = objectMapper.readValue(customerJournalRequestString, TransactionJournalDto.class);
        log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | Exception occurred while persisting loan disbursements update into the database | Exception details: {}",
                exception.getLocalizedMessage());
        saveJournalPostingRequest(dto, journalResponseStatus,
                transactionType, null);

        int index = 0;
        if (successfulJournalTransactionIds != null && successfulJournalTransactionIds.size() > 0) {
            while (index < successfulJournalTransactionIds.size()) {
                journalReversal(successfulJournalTransactionIds.get(index));
                index++;
            }
        }
        updateConsumedPortfolioLimit(modelMapper.map(loanRequest, LoanDto.class), consumedPortfolioRepo);
        throw new InternalErrorException(exception.getMessage());
    }

    // Helper method to handle journal posting failure
    private void handleJournalPostingFailure(LoanRequestModel loanRequest, JournalResponseStatus journalStatusResponse) {
        if (!loanRequest.isPlacement()) {
//            loanRequest.setLoanAccount(null);
        }
        loanRequestRepository.save(loanRequest);
        log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | Disbursement Failed. Journal posting could not be completed: error: {} ",
                journalStatusResponse.getError_message());
        throw new InternalErrorException("Disbursement Failed. Journal posting could not be completed: error: " + journalStatusResponse.getError_message());
    }

    @Transactional
    public void persistLoanUpdates(LoanRequestModel loanRequest, Collection<LoanTranchModel> loanDisbursements,
                                   Map<String, String> loanMap,
                                   AuditMetaInfoDto auditMetaInfoDto,
                                   Collection<LoanTranchModel> updatedLoanDisbursementModels, JournalResponseStatus journalStatusResponse, String customerJournalRequestString,
                                   Collection<EquityContributionModel> equityContributionModels, Collection<ChargeAndTaxModel> chargeAndTaxModels) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        UUID loanId = loanRequest.getLoanId();
        LoanModel updatedLoanModel = null;
        try {
            if (LoanRequestType.TRANCH_ADDITION.equals(loanRequest.getLoanRequestType())) {
                Collection<LoanTranchModel> tranchModels = loanTranchRepository.saveAll(loanRequest.getTranches());
                loanRequest.setTranches(loanTranchRepository.saveAll(tranchModels));
                loanRequestRepository.save(loanRequest);
                updateChargesWithLoanId(loanRequest.getRequestId(), loanId);
            } else if (loanRequest.getLoanId() == null) {
                LoanModel loanModel = new LoanModel();
                BeanUtils.copyProperties(loanRequest, loanModel);
                if (TranchMethodEnum.AdhocTranche.equals(loanRequest.getApplicableTranchMethod()) &&
                        (updatedLoanDisbursementModels == null || updatedLoanDisbursementModels.isEmpty()) || loanRequest.isCreditLine()) {
                    loanModel.setStatus(LoanStatus.APPROVED);
                    loanModel.setApplicationStage(LoanActivityState.APPROVED);
                } else {
                    loanModel.setStatus(LoanStatus.DISBURSED);
                    loanModel.setApplicationStage(LoanActivityState.PERFORMING);
                    loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                }
                loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
                loanModel.setIsLoanRecord(true);
                loanModel.setIsLoanRequest(false);
                updatedLoanModel = loanRepository.save(loanModel);
                loanId = updatedLoanModel.getLoanId();
                updateChargesWithLoanId(loanRequest.getRequestId(), loanId);

                updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
                loanRequest.setLoanId(updatedLoanModel.getLoanId());
                loanRequest.setIsLoanRequest(true);
                loanRequest.setIsLoanRecord(false);
                loanRequest.setIsLoanDraft(false);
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
            }

            Double totalDisbursedAmount;
            if (loanId != null) {
                // log transaction requests payloads and responses into the respective disbursements records & chargesAndTax records
                updateAndSaveDisbursements(loanRequest, updatedLoanDisbursementModels, customerJournalRequestString, journalStatusResponse);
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

                    if (loanModel != null) {
                        loanModel.setDisburseAmount(BigDecimal.valueOf(totalDisbursedAmount));
                        loanModel.setLastModifiedBy(userProfile.getUsername());
                        loanModel.setLastModifiedById(userProfile.getId());
                        loanModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                        loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                        commonUtil.checkAndUpdateLoanLoanEffectiveDate(loanModel);
                        loanRepository.save(loanModel);
                    }
                    // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                    if (!loanRequest.isCreditLine()) {
                        inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_DISBURSEMENT_EVENT,
                                true, loanId);
                        emailNotificationService.sendLoanDisbursementEmailNotification(updatedLoanModel, totalDisbursedAmount);
                    }
                }
            }

            //upon successful disbursement generate repayment schedule
            if (updatedLoanDisbursementModels != null && !updatedLoanDisbursementModels.isEmpty()) {
                generateRepaymentSchedule(loanId, loanMap);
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
                                                     Map<String, String> loanMap) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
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
                loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
            }
            loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
            loanModel.setIsLoanRecord(true);
            loanModel.setIsLoanRequest(false);
            commonUtil.checkAndUpdateLoanLoanEffectiveDate(loanModel);
            LoanModel updatedLoanModel = loanRepository.save(loanModel);
            //classify loan
            commonUtil.loanPerformance(updatedLoanModel,LocalDate.now());
            loanId = updatedLoanModel.getLoanId();
            updateChargesWithLoanId(loanRequest.getRequestId(), loanId);

            updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
            loanRequest.setLoanId(updatedLoanModel.getLoanId());
            loanRequest.setIsLoanRequest(true);
            loanRequest.setIsLoanRecord(false);
            loanRequest.setIsLoanDraft(false);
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
                                            JournalResponseStatus journalStatusResponse) {
        updatedLoanDisbursementModels
                .forEach(disbursement -> {
                    disbursement.setJournal_request_body(customerJournalRequestString);
                    disbursement.setJournal_response_body(journalStatusResponse.getJournal_response_body());
                    disbursement.setDisbursementStatus(journalStatusResponse.is_posting_success() ? DisbursementStatusEnum.DISBURSED : DisbursementStatusEnum.PENDING);
                    disbursement.setDisbursed(journalStatusResponse.is_posting_success());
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
    protected void generateRepaymentSchedule(UUID loanId, Map<String, String> loanMap) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, false, false, false, false);

        Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection = loanRepaymentScheduleRepository.findByLoanId(loanId);
        LocalDate    dueDate = getLongestDueDateForLoanId(repaymentScheduleModelCollection, loanId);
        loanMap.put("MaturityDate", Timestamp.valueOf(dueDate.atStartOfDay()).toString());

        Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
        if (loanOptional.isPresent()) {
            LoanModel loan = loanOptional.get();
            loan.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));

            loanRepository.save(loan);
        }

    }

    private LocalDate getLongestDueDateForLoanId(Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection, UUID loanId) {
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
                                                            AccountEventEnum eventName, List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
                                                            List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries, Collection<ChargeAndTaxModel> chargeAndTaxModels) {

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
                                            .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                            .build();

                                    chargeAndTaxCreditEntries.add(chargeCreditEntry);
                                    chargeAndTaxDebitEntries.add(chargeDebitEntry);

                                    // create a chargeAndTax object representing the transaction that will later be logged into the database
                                    ChargeAndTaxModel chargeModel = createChargeObjectAppendToCollections(loanDetailDto, loanDisbursement, charge, totalPayableCharge);
                                    chargeAndTaxModels.add(chargeModel);

                                    // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                    if (charge.getChargeApplicableTaxArray() != null) {
                                        charge.getChargeApplicableTaxArray().stream()
                                                .forEach((applicableTax) -> {
                                                    String accessToken = CommonUtil.getCurrentUserToken();

                                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTaxId().toString(), CommonUtil.prependBearerToAccessToken(accessToken));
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
                                                                    .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                                                    .build();

                                                            chargeAndTaxCreditEntries.add(taxCreditEntry);
                                                            chargeAndTaxDebitEntries.add(taxDebitEntry);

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

                            if (chargeResponseBodyDto.getData().getCharge_value() != null) {
                                chargeResponseBodyDto.getData().getCharge_value()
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

                            if (chargeResponseBodyDto.getData().getCharge_applicable_taxes() != null) {
                                chargeResponseBodyDto.getData().getCharge_applicable_taxes()
                                        .forEach(applicableTax -> {
                                            ChargeApplicableTaxDto applicableTaxDto = new ChargeApplicableTaxDto();
                                            applicableTaxDto.setTaxId(UUID.fromString(applicableTax.getTax_id()));
                                            applicableTaxDto.setTaxName(applicableTax.getTax_name());
                                            taxes.add(applicableTaxDto);
                                        });
                            }

                            if (chargeResponseBodyDto.getData().getCharge_impacted_ledgers() != null) {
                                chargeResponseBodyDto.getData().getCharge_impacted_ledgers()
                                        .forEach(impactedLedger -> {
                                            ImpactedLedgerDto impactedLedgerDto = new ImpactedLedgerDto();
                                            impactedLedgerDto.setLedgerId(UUID.fromString(impactedLedger.getLedger_id()));
                                            impactedLedgerDto.setLedgerName(impactedLedger.getLedger_name());
                                            impactedLedgerDto.setLedgerCode(impactedLedger.getLedger_code());
                                            impactedLedgers.add(impactedLedgerDto);
                                        });
                            }

                            ChargeResponseDto chargeResponseDto = ChargeResponseDto.builder()
                                    .name(chargeResponseBodyDto.getData().getName())
                                    .currency(chargeResponseBodyDto.getData().getCurrency())
                                    .currencyId(chargeResponseBodyDto.getData().getCurrency_id())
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
                                                         AccountEventEnum eventName, List<TransactionJournalDto.CreditEntries> chargeAndTaxCreditEntries,
                                                         List<TransactionJournalDto.DebitEntries> chargeAndTaxDebitEntries, Collection<ChargeAndTaxModel> chargeAndTaxModels) {

        String accessToken = CommonUtil.getCurrentUserToken();
        String disbursementType = (loanDetailDto.isTranchEnabled() ? "Tranch Disbursement" : "Principal Disbursement");

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ChargeAndTaxResponse chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Iterate through all applied tax, calculate the tax amount charged, create a journal and add to the customerJournalList
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            if (taxResponseBodyDto != null) {
                                BigDecimal totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), approvedPrincipleAmount);

                                Optional<TaxResponseBodyDto.TaxData.TaxImpactedLedger> taxLedger = CommonUtil
                                        .getTaxLedgerCode(taxResponseBodyDto.getData().getTax_impacted_ledgers());

                                // If totalPayableTax is > 0 then create a journal for the charge
                                if (taxLedger.isPresent() && totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
                                    TransactionJournalDto.CreditEntries taxCreditEntry = TransactionJournalDto.CreditEntries.builder()
                                            .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                            .creditNarration(String.format("%s - %s - Loan: %s - Loan Ref: %s", disbursementType, tax.getChargeName(), loanDetailDto.getLoanProductName(), loanDetailDto.getLoanAccount()))
                                            .creditAccountNumber(taxLedger.get().getLedger_code())
                                            .build();

                                    TransactionJournalDto.DebitEntries taxDebitEntry = TransactionJournalDto.DebitEntries.builder()
                                            .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                            .debitNarration(String.format("%s - %s deduction on - Loan: %s - Loan Ref: %s", disbursementType, tax.getChargeName(), loanDetailDto.getLoanProductName(), loanDetailDto.getLoanAccount()))
                                            .debitAccountNumber(loanDetailDto.getPrimaryAccount())
                                            .build();

                                    chargeAndTaxCreditEntries.add(taxCreditEntry);
                                    chargeAndTaxDebitEntries.add(taxDebitEntry);

                                    // create a chargeAndTax object representing the transaction that will later be logged into the database
                                    ChargeAndTaxModel taxModel = createTaxObjectAppendToCollections(loanDetailDto, disbursementModel, taxResponseBodyDto, totalPayableTax);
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
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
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
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            return calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), amount);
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
                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));

                        totalPayableTaxOnCharges = chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                .map((applicableTax) -> {
                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), CommonUtil.prependBearerToAccessToken(accessToken));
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
        return CommonUtil.roundBigDecimalAmount(totalTax);
    }

    @SneakyThrows
    public JournalResponseStatus postJournalEntry(TransactionJournalDto transactionJournalDto) {

        JournalResponseStatus journalResponseStatus;
        String errors = null;
        String token =  "Bearer " + CommonUtil.getCurrentUserToken();
        String requestId = transactionJournalDto.getRequestId();
        ResponseEntity<String> response;
        try {
            log.info("postJournalEntry() invoked with payload: {}", objectMapper.writeValueAsString(transactionJournalDto));
            response = transactionJournalCreatorClient.createTransactionJournalEntry(transactionJournalDto, token);

            JsonNode journalResponseNode = getJsonNode(response);

            log.info("postJournalEntry() received response: {}", response.getBody());

            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            errors = journalResponseNode.has("Errors") ? "Errors" : "errors";
            String errorMessage = journalResponseNode.has("ErrorMessage") ? "ErrorMessage" : "errorMessage";
            String value = journalResponseNode.has("Value") ? "Value" : "value";
            String transactionId = journalResponseNode.has("TransactionId") ? "TransactionId" : "transactionId";
            String responseCode = journalResponseNode.has("responseCode") ? "responseCode" : "ResponseCode";
            String journalTransactionId;
            String journalResponseCode;

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get(value).get(transactionId).asText();
                journalResponseCode = journalResponseNode.get(responseCode).asText();
                log.info("Journal posted successfully: Success code: {} Response Message Body: {}", response.getStatusCode(), response.getBody());
            } else {
                // Addresses the issue where CAMs actually executes the transaction successfully but then returns an error in the response.
                // This code segment will query CAMs to confirm whether there is a transaction with this request Id.
                if (requestId != null && HttpStatus.INTERNAL_SERVER_ERROR.equals(response.getStatusCode())) {
                    TransactionResponseBodyDto transactionResponse = accountTransactionsRetriever.getTransactionByRequestId(requestId);
                    Optional<TransactionResponseBodyDto.Transaction> transactionOptional = transactionResponse.getTransactions()
                            .stream()
                            .filter(transaction -> CommonUtil.bigDecimalFuzzyCompare(transaction.getTransactionAmount(),
                                    transactionJournalDto.getDebitEntries()
                                            .stream().map(TransactionJournalDto.DebitEntries::getDebitAmount)
                                            .reduce(BigDecimal.ZERO, BigDecimal::add), BigDecimal.valueOf(0.01)) == 0)
                            .findFirst();
                    if (transactionOptional.isPresent()) {
                        TransactionResponseBodyDto.Transaction transaction = transactionOptional.get();
                        return JournalResponseStatus.builder()
                                .transactionId(transaction.getTransactionId())
                                .is_posting_success(true)
                                .journal_response_body(journalResponseNode.toString())
                                .build();
                    }
                }
                errors = journalResponseNode.get(errors).asText() + " | " + journalResponseNode.get(errorMessage).asText();
                log.error("An error occurred while trying to post journal transaction: Exception details: {}", errors);
                throw new InternalErrorException("An error occurred while trying to post journal transaction: Exception details: " + objectMapper.writeValueAsString(transactionJournalDto) + " | " + objectMapper.writeValueAsString(journalResponseNode));
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(journalResponseNode.toString())
                    .responseCode(journalResponseCode)
                    .error_message(errors)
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

            accountdetails = accountRetrieverClient.fetchAccountDetails(disbursementAccount, CommonUtil.prependBearerToAccessToken(accessToken));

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


    public void saveJournalPostingRequest(TransactionJournalDto dto,
                                          JournalResponseStatus responseStatus,
                                          String transactionType, JournalPostingModel oldJournalRecord) throws JsonProcessingException {

        String journalResponseJson = objectMapper.writeValueAsString(responseStatus);
        String journalRequestJson = objectMapper.writeValueAsString(dto);

        TransactionJournalDto.DebitEntries debit = dto.getDebitEntries().get(0); // assuming 1 entry
        TransactionJournalDto.CreditEntries credit = dto.getCreditEntries().get(0); // assuming 1 entry

        JournalPostingModel journal;

        if (oldJournalRecord != null) {
            journal = oldJournalRecord;
            journal.setUpdatedAt(LocalDateTime.now());
        } else {
            // Create new record if no existing record
            journal = new JournalPostingModel();
            journal.setCreatedAt(LocalDateTime.now());
        }
        journal.setRequestId(dto.getRequestId());
        journal.setLoanContractId(dto.getLoanContractId());
        journal.setTransactionType(transactionType);
        journal.setInitiatedByBranchCode(dto.getInitiatedByBranchCode());
        journal.setApprovedByBranchCode(dto.getApprovedByBranchCode());
        journal.setInitiatedDate(dto.getInitiatedDate());
        journal.setCurrency(dto.getCurrencyCode());
        journal.setLoanAccount(dto.getLoanContractId());
        journal.setDebitAccountNumber(debit.getDebitAccountNumber());
        journal.setDebitNarration(debit.getDebitNarration());
        journal.setDebitAmount(debit.getDebitAmount());
        journal.setCreditAccountNumber(credit.getCreditAccountNumber());
        journal.setCreditNarration(credit.getCreditNarration());
        journal.setCreditAmount(credit.getCreditAmount());
        journal.setResponseMessage(journalResponseJson);
        journal.setTransactionId(responseStatus.getTransactionId());
        journal.setRequestDescription(journalRequestJson);
        journal.setResponseCode(responseStatus.getResponseCode());
        journal.setPaymentStatus(responseStatus.is_posting_success() ? "SUCCESSFUL" : "FAILED");
        journal.setValueDate(dto.getValueDate());

        journalPostingRepository.save(journal);
    }

    private ResponseEntity<String> getActualStatus(String requestId) {
        ResponseEntity<String> response = null;
        try {
            String url = String.format("%s%s?RequestId=%s%s", transactionBaseUrl, getStatusByRequestId, requestId, 1);
            log.info("Status check URL: {} ", url);
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> requestEntity = new HttpEntity<>("", headers);
            response = restTemplate.exchange(url, HttpMethod.GET, requestEntity, String.class);
            log.info("Response for Status check| Request Id:: {} | Response:: {} ", requestId,
                    objectMapper.writeValueAsString(response));
        } catch (Exception e) {
            log.error("Exception in Status Check | Request Id: {} | {}", requestId, e);
        }
        return response;
    }

    private SingleInquiryResp.Value handleStatusCheckResponse(ResponseEntity<String> response, JournalPostingModel trans) {
        if (response == null || !response.getStatusCode().is2xxSuccessful()) {
            handleErrorResponse(response);
            return null;
        }
        try {
//            JournalPostingModel journalPostingModel = new JournalPostingModel();
            SingleInquiryResp jPResp = objectMapper.readValue(response.getBody(),
                    SingleInquiryResp.class);

            if (jPResp == null) {
                log.warn("Status check response is null");
                return null;
            }
            //SUCCESS
            if (jPResp.isSuccess() && jPResp.getResponseCode().equals("000")) {

                List<SingleInquiryResp.Value> valueList = jPResp.getValue();

                for (SingleInquiryResp.Value item : valueList) {

                    if (Objects.equals(item.getRequestId(), trans.getRequestId() +"1")) {
                        String resp = objectMapper.writeValueAsString(item);
                        if (item.getTransactionIndex() != null  && item.isPosted() && item.getTransactionId() != null) {

                            // Recreate the DTO from stored request JSON
                            TransactionJournalDto dto = objectMapper.readValue(trans.getRequestDescription(), TransactionJournalDto.class);

                            JournalResponseStatus responseStatus = JournalResponseStatus.builder()
                                    .transactionId(item.getTransactionId())
                                    .is_posting_success(true)
                                    .responseCode(jPResp.getResponseCode())
                                    .build();
                            saveJournalPostingRequest(dto, responseStatus,
                                    trans.getTransactionType(), trans);

                            log.info("Request Id {} was successful and it is now updated to SUCCESSFUL:",
                                    trans.getRequestId());
                        } else {
                            // Recreate the DTO from stored request JSON
                            TransactionJournalDto dto = objectMapper.readValue(trans.getRequestDescription(), TransactionJournalDto.class);
                            JournalResponseStatus responseStatus = JournalResponseStatus.builder()
                                    .is_posting_success(false)
                                    .responseCode(jPResp.getResponseCode())
                                    .build();
                            saveJournalPostingRequest(dto, responseStatus,
                                    trans.getTransactionType(), trans);
                            log.info("Request Id {} has no transaction id, updated status to FAILED",
                                    trans.getRequestId());
                        }
                        return item;
                    }
                }
            }else if (jPResp.getResponseCode().equals("003")) {
                // Recreate the DTO from stored request JSON
                TransactionJournalDto dto = objectMapper.readValue(trans.getRequestDescription(), TransactionJournalDto.class);
                JournalResponseStatus responseStatus = JournalResponseStatus.builder()
                        .is_posting_success(false)
                        .responseCode(jPResp.getResponseCode())
                        .build();
                saveJournalPostingRequest(dto, responseStatus,
                        trans.getTransactionType(), trans);
                log.info("Request Id {} actually failed, updated status to FAILED",
                        trans.getRequestId());
            }
        } catch (JsonProcessingException e) {
            log.error("Json processing error: ", e);
            //throw new RuntimeException(e);
        } catch (Exception e) {
            log.error("Unable to decode the response due to JSON parsing error: {}", response.getBody(), e);
        }
        return null;
    }


    public void handleErrorResponse(ResponseEntity<String> response) {
        if (response == null) {
            log.info("No response received from the server");
        } else if (response.getStatusCode().is4xxClientError()) {
            log.error("Invalid or expired token");
        } else {
            log.error("Oops! An error occurred while processing your request. Kindly contact the systems administrator");
        }
    }

}