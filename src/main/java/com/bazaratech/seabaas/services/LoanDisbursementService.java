package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.FieldConstants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.response.JournalResponseBodyDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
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
    private final ObjectMapper objectMapper;

    @Autowired
    public LoanDisbursementService(final LoanRepository loanRepository, final RetrieveProductDetails productDetails,
                                     final CustomerJournalCreatorClient customerJournalCreatorClient, final ObjectMapper objectMapper) {
        this.loanRepository = loanRepository;
        this.productDetails = productDetails;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Invokes /postJournal API provided by peerless team to disburse the loan into provided customer
     * primary account number
     *
     * @param loan         - the Loan Object
     * @param accessToken  - accessToken
     * @return
     */
    @Transactional
    public JournalResponseBodyDto disburseLoanToCustomer(final LoanModel loan, final String accessToken) {

        log.info("disburseLoanToCustomer invoked. ");

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                AccountEventEnum.Disbursement);

        if (!accountingEntry.isPresent()) {
            throw new BadRequestException("Account Event 'Disbursement' is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        } else if (accountingEntry.get().getDebitLedger() == null || accountingEntry.get().getDebitLedger().getGl() == null){
            throw new BadRequestException("Debit Ledger or Debit AccountNumber is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        }

        CustomerJournalDto customerJournalDto = createCustomerJournalDtoObject(loan, accountingEntry.get().getDebitLedger().getAccountNumber());

        JournalResponseBodyDto customerJournalResponse = postJournalEntry(customerJournalDto);

        saveLoanDisbursementDetails(loan, accountingEntry, customerJournalResponse.getRequestId());

        return customerJournalResponse;
    }

    @Transactional
    private void saveLoanDisbursementDetails(LoanModel loan, Optional<AccountingEntryDto> accountingEntry, final String requestId) {
        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(
                loan);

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
     * @param customerJournalDto - the journal object to be sent as payload
     * @return @{@link JournalResponseBodyDto}
     */
    public JournalResponseBodyDto postJournalEntry(CustomerJournalDto customerJournalDto) {
        ResponseEntity<JournalResponseBodyDto> customerJournalDtoResponse =
                customerJournalCreatorClient.createCustomerJournalEntry(customerJournalDto);
        JournalResponseBodyDto customerJournalResponse = customerJournalDtoResponse.getBody();

        if (!customerJournalDtoResponse.getStatusCode().is2xxSuccessful() || customerJournalResponse.isHasError()) {
            throw new InternalErrorException("An error occurred while trying to post the journal: Error Details" + customerJournalDtoResponse.getBody().getErrorMessage());
        }
        return customerJournalResponse;
    }

    /**
     * creates journal request object required while posting the journal to /postJournal API
     *
     * @param loan  - the Loan Object
     * @return @{@link CustomerJournalDto}
     */
    public CustomerJournalDto createCustomerJournalDtoObject(final LoanModel loan, final String debitAccountNumber) {

        // We are crediting the bank's account
        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAmount(loan.getPrincipal().doubleValue())
                .creditAccountNumber(debitAccountNumber)
                .creditNarration("Disbursing loan amount of "+loan.getPrincipal().doubleValue()+" to customer -" + loan.getCustomerName()+"")
                .build();

        // We are debiting the customer's account
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(loan.getPrincipal().doubleValue())
                .debitAccountNumber(loan.getDisburseAcct())
                .debitNarration("Receiving loan amount of " + loan.getPrincipal().doubleValue())
                .build();

        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loan.getApprover())
                .approvedBy(loan.getApprover())
                .postedBy(loan.getApprover())
                .transactionCategory(TRANSACTION_CATEGORY) // 0 - means it's bank induced transaction
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loan.getApproverBranch())
                .approvedByBranchCode(loan.getApproverBranch()) // need to change this
                .postedByBranchCode("") // need to change this
                .thirdPartySource(SYSTEM_NAME)
                .currencyCode(loan.getCurrency())
                .approvedDate(loan.getApprovedDate().toLocalDateTime())
                .initiatedDate(loan.getApprovedDate().toLocalDateTime())
                .valueDate(LocalDateTime.now())
                .postedDate(LocalDateTime.now())
                .creditEntries(List.of(creditEntries))
                .debitEntries(List.of(debitEntries))
                .build();

        return customerJournalDto;
    }

    /**
     * creates the Loan-Details-Model Object that's required in the invoking method
     * for persisting into the database
     *
     * @param loan  - the Loan Object
     * @return
     */
    public DisburseLoanDetailsModel createDisburseLoanDetailsModelObject(final LoanModel loan) {

        DisburseLoanDetailsModel disburseLoanDetailsModel = new DisburseLoanDetailsModel();
        disburseLoanDetailsModel.setLoanId(loan);
        disburseLoanDetailsModel.setApprovedBy(loan.getApprover());
        disburseLoanDetailsModel.setDisbursementMethod(loan.getDisburseMethod().name());
        disburseLoanDetailsModel.setApprovedById(loan.getApprovedById());
        disburseLoanDetailsModel.setCreatedBy(loan.getCreatedBy());
        disburseLoanDetailsModel.setCreatedById(loan.getCreatedById());
        disburseLoanDetailsModel.setDateCreated(LocalDateTime.now());
        disburseLoanDetailsModel.setApprovedDate(loan.getApprovedDate().toLocalDateTime());
        disburseLoanDetailsModel.setTenantId(loan.getTenantId());

        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        return disburseLoanDetailsModel;
    }
}
