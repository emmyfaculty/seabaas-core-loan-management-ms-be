package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
public class LoanDisbursementService {

    private final LoanRepository loanRepository;
    private final RetrieveProductDetails productDetails;
    private final CustomerJournalCreatorClient customerJournalCreatorClient;
    private ObjectMapper objectMapper;

    @Autowired
    public LoanDisbursementService(final LoanRepository loanRepository, final RetrieveProductDetails productDetails,
                                   final CustomerJournalCreatorClient customerJournalCreatorClient,
                                   final ObjectMapper objectMapper) {
        this.loanRepository = loanRepository;
        this.productDetails = productDetails;
        this.objectMapper = objectMapper;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
    }

    /**
     * Invokes /postJournal API provided by peerless team to disburse the loan into provided customer
     * primary account number
     *
     * @param loan        - the Loan Object
     * @param accessToken - accessToken
     * @return
     */
    @Transactional
    public String disburseLoanToCustomer(final LoanModel loan, final String accessToken) {

        log.info("disburseLoanToCustomer invoked. ");

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                AccountEventEnum.Disbursement);

        if (accountingEntry.isEmpty()) {
            throw new BadRequestException("Account Event 'Disbursement' is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        } else if (accountingEntry.get().getDebitLedger() == null || accountingEntry.get().getDebitLedger().getGl() == null) {
            throw new BadRequestException("Debit Ledger or Debit AccountNumber is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        }

        CustomerJournalDto customerJournalRequestDto = createCustomerJournalDtoObject(loan, accountingEntry.get().getDebitLedger().getAccountNumber());
        String customerJournalRequestString = "";
        try {
            customerJournalRequestString = objectMapper.writeValueAsString(customerJournalRequestDto);
        } catch (JsonProcessingException exception) {
            log.error("Exception occurred while converting customerJournalDto Object to a json string" + exception.getMessage());
        }
        String customerJournalResponse = postJournalEntry(customerJournalRequestDto);

        saveLoanDisbursementDetails(loan, accountingEntry, customerJournalRequestString, customerJournalResponse);

        return customerJournalResponse;
    }

    @Transactional
    private void saveLoanDisbursementDetails(LoanModel loan, Optional<AccountingEntryDto> accountingEntry,
                                             final String customerJournalRequest, final String customerJournalResponse) {
        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(loan,
                customerJournalRequest, customerJournalResponse);

        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        loan.setApplicationStage(LoanActivityState.PERFORMING);
        loan.setDisburseDate(getCurrentTimestamp());
        loan.setDisbursementAccountLedgerId(accountingEntry.get().getDebitLedger().getId().toString());
        loan.setLastModifiedDate(getCurrentTimestamp());
        loan.setDisburseLoanDetailsCollection(disburseLoanDetailsModels);
        loan.setLoanRecord(true);
        loan.setLoanRequest(false);
        loan.setStatus(LoanStatus.DISBURSED);
        loanRepository.save(loan);
    }

    /**
     * Creates a journal entry on /postJournal API endpoint
     *
     * @param customerJournalDto - the journal object to be sent as payload
     */
    public String postJournalEntry(CustomerJournalDto customerJournalDto) {

        ResponseEntity<String> customerJournalDtoResponse =
                customerJournalCreatorClient.createCustomerJournalEntry(customerJournalDto);

        JsonNode journalResponseNode = null;
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            journalResponseNode = objectMapper.readTree(customerJournalDtoResponse.getBody());
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }

        String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";

        if (!journalResponseNode.get(isSuccessLabel).asBoolean()) {
            log.error("An error occurred while trying to post the journal. Exception Details:" + journalResponseNode.get("ErrorMessage").asText());
            throw new InternalErrorException("An error occurred while trying to post the journal. Exception Details:" +
                    journalResponseNode.get("ErrorMessage").asText());
        }

        String journalResponseJsonString = "";
        try {
            journalResponseJsonString = objectMapper.writeValueAsString(journalResponseNode);
        } catch (JsonProcessingException exception) {
            log.error("Exception occurred while converting customerJournalResponseDto Object to a json string" + exception.getMessage());
        }
        return journalResponseJsonString;
    }

    /**
     * creates journal request object required while posting the journal to /postJournal API
     *
     * @param loan - the Loan Object
     * @return @{@link CustomerJournalDto}
     */
    public CustomerJournalDto createCustomerJournalDtoObject(final LoanModel loan, final String debitAccountNumber) {

        // We are crediting the customer's bank account
        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAmount(loan.getPrincipal().doubleValue())
                .creditAccountNumber(loan.getDisburseAcct())
                .creditNarration("Receiving loan amount of " + loan.getCurrency() + ". " + loan.getPrincipal().doubleValue() + "" +
                        "for loan applied")
                .build();

        // We are debiting the bank's account
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(loan.getPrincipal().doubleValue())
                .debitAccountNumber(debitAccountNumber)
                .debitNarration("Loan disbursement of amount " + loan.getCurrency() + ". " + loan.getPrincipal().doubleValue() + " to customer " +
                        "-Name:" + loan.getCustomerName() + " accountNumber:" + loan.getDisburseAcct())
                .build();

        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loan.getApprover())
                .approvedBy(loan.getApprover())
                .transactionCategory(TRANSACTION_CATEGORY)
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loan.getApproverBranch())
                .approvedByBranchCode(loan.getApproverBranch()) // need to change this
                .thirdPartySource(SYSTEM_NAME)
                .initiatedDate(getUTCDateTimeStamp())
                .currencyCode(loan.getCurrency())
                .approvedDate(getUTCDateTimeStamp())
                .valueDate(getUTCDateTimeStamp())
                .creditEntries(List.of(creditEntries))
                .debitEntries(List.of(debitEntries))
                .build();

        return customerJournalDto;
    }

    /**
     * creates the Loan-Details-Model Object that's required in the invoking method
     * for persisting into the database
     *
     * @param loan - the Loan Object
     * @return
     */
    public DisburseLoanDetailsModel createDisburseLoanDetailsModelObject(final LoanModel loan,
                                                                         final String customerJournalRequest, final String customerJournalResponse) {

        JsonNode journalResponseNode = null;
        boolean isDisbursementSuccess;
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            journalResponseNode = objectMapper.readTree(customerJournalResponse);
            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            isDisbursementSuccess = journalResponseNode.get(isSuccessLabel).asBoolean();
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }

        DisburseLoanDetailsModel disburseLoanDetailsModel = new DisburseLoanDetailsModel();
        disburseLoanDetailsModel.setLoanId(loan);
        disburseLoanDetailsModel.setApprovedBy(loan.getApprover());
        disburseLoanDetailsModel.setDisbursementMethod(loan.getDisburseMethod().name());
        disburseLoanDetailsModel.setApprovedById(loan.getApprovedById());
        disburseLoanDetailsModel.setCreatedBy(loan.getCreatedBy());
        disburseLoanDetailsModel.setCreatedById(loan.getCreatedById());
        disburseLoanDetailsModel.setDateCreated(LocalDateTime.now());
        disburseLoanDetailsModel.setApprovedDate(loan.getApprovedDate().toLocalDateTime() != null ? loan.getApprovedDate().toLocalDateTime() : null);
        disburseLoanDetailsModel.setTenantId(loan.getTenantId());
        disburseLoanDetailsModel.setDisbursementSuccess(isDisbursementSuccess);
        disburseLoanDetailsModel.setJournal_request_body(customerJournalRequest);
        disburseLoanDetailsModel.setJournal_response_body(customerJournalResponse);
        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        return disburseLoanDetailsModel;
    }
}
