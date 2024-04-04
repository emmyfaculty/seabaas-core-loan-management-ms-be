package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.JournalResponseBodyDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
     * @param accessToken  - the approver's accessToken
     * @return
     */
    public JournalResponseBodyDto disburseLoanToCustomer(final LoanModel loan, final String accessToken) throws JsonProcessingException {

        log.info("disburseLoanToCustomer invoked. ProductId "+ loan.getProductId());

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntry(),
                AccountEventEnum.Disbursement);
        log.info("Retrieved Accounting Entry as" + accountingEntry.get().getAccountEvent());

        if (!accountingEntry.isPresent()) {
            throw new BadRequestException("Account Event 'Disbursement' is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        } else if (accountingEntry.get().getDebitLedger() == null || accountingEntry.get().getDebitLedger().getGl() == null){
            throw new BadRequestException("Debit Ledger or Debit AccountNumber is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        }

        String approverUsername = loan.getApprover();

        CustomerJournalDto customerJournalDto = createCustomerJournalDtoObject(loan, accountingEntry.get().getDebitLedger().getAccountNumber(), approverUsername);

        ResponseEntity<JournalResponseBodyDto> customerJournalDtoResponse =
                customerJournalCreatorClient.createCustomerJournalEntry(customerJournalDto);

        if (!customerJournalDtoResponse.getStatusCode().is2xxSuccessful()) {
            throw new InternalErrorException("An error occurred while trying post journal for " +
                    "loan account[ " + loan.getLoanAccount() + "]. Kindly contact systems administrator");
        }

        JournalResponseBodyDto customerJournalResponse = customerJournalDtoResponse.getBody();
        if (customerJournalResponse.isHasError()) {
            throw new BadRequestException("An error occurred while trying post journal for " +
                    "loan account[ " + loan.getLoanAccount() + "]. Error message: " + customerJournalResponse.getErrorMessage());
        }

        String customerJournalJsonString = "";
        String customerJournalResponseJsonString = "";
        try {
            customerJournalJsonString = objectMapper.writeValueAsString(customerJournalDto);
            customerJournalResponseJsonString = objectMapper.writeValueAsString(customerJournalDtoResponse.getBody());
        } catch (JsonProcessingException ex) {
            log.error("JSON processing exception occurred while converting journal request and response object to json objects: " + ex.getMessage());
        }
        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(
                loan, approverUsername);
        disburseLoanDetailsModel.setJournalPostingRequest(customerJournalJsonString);
        disburseLoanDetailsModel.setJournalPostingResponse(customerJournalResponseJsonString);

        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        loan.setApplicationStage(LoanActivityState.PERFORMING);
        loan.setDisburseDate(getCurrentTimestamp());
        loan.setDisbursementAccountLedgerId(accountingEntry.get().getDebitLedger().getId().toString());
        loan.setLastModifiedDate(getCurrentTimestamp());
        loan.setDisburseLoanDetailsCollection(disburseLoanDetailsModels);
        loan.setLoanRecord(true);
        loan.setLoanRequest(false);
        loanRepository.save(loan);

        return customerJournalResponse;
    }

    /**
     * creates journal request object required while posting the journal to /postJournal API
     *
     * @param loan             - the Loan Object
     * @param approverUsername - the loan approver's username
     * @return
     */
    public CustomerJournalDto createCustomerJournalDtoObject(final LoanModel loan, final String debitAccountNumber, final String approverUsername) {

        // We are creating a credit entry for the customer's account
        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAmount(loan.getPrincipal())
                .creditAccountNumber(loan.getDisburseAcct())
                .creditNarration("")
                .build();

        // We are creating a debit entry for the lender
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(loan.getPrincipal())
                .debitAccountNumber(debitAccountNumber)
                .debitNarration("Disbursing loan to customer -" + loan.getCustomerName()+"")
                .build();

        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(approverUsername)
                .approvedBy(approverUsername)
                .postedBy(approverUsername)
                .transactionCategory(0)
                .transactionSource(2)
                .transactionSubSource(1)
                .initiatedByBranchCode(loan.getApproverBranch()) // need to change this
                .approvedByBranchCode(loan.getApproverBranch()) // need to change this
                .postedByBranchCode(loan.getApproverBranch()) // need to change this
                .thirdPartySource("WithinBankTransfer")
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
     * @param loan                 - the Loan Object
     * @param loanApproverUsername - the Loan approver's username
     * @return
     */
    public DisburseLoanDetailsModel createDisburseLoanDetailsModelObject(final LoanModel loan, final String loanApproverUsername) {

        DisburseLoanDetailsModel disburseLoanDetailsModel = new DisburseLoanDetailsModel();
        disburseLoanDetailsModel.setLoanId(loan);
        disburseLoanDetailsModel.setApprovedBy(loanApproverUsername);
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
