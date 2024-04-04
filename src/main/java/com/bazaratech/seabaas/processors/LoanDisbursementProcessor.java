package com.bazaratech.seabaas.processors;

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
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import javax.swing.text.html.Option;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class LoanDisbursementProcessor {

    private final LoanRepository loanRepository;
    private final RetrieveProductDetails productDetails;
    private final CustomerJournalCreatorClient customerJournalCreatorClient;

    @Autowired
    public LoanDisbursementProcessor(final LoanRepository loanRepository, final RetrieveProductDetails productDetails,
                                     final CustomerJournalCreatorClient customerJournalCreatorClient) {
        this.loanRepository = loanRepository;
        this.productDetails = productDetails;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
    }

    /**
     * Invokes /postJournal API provided by peerless team to disburse the loan into provided customer
     * primary account number
     *
     * @param loan         - the Loan Object
     * @param accessToken  - the approver's accessToken
     * @param loanApprover - user dto object
     * @return
     */
    public JournalResponseBodyDto disburseLoanToCustomer(final LoanModel loan, final String accessToken,
                                          final UserDto loanApprover) {


        // step2: api request to fetch accounting entries from product endpoint:
        // get -> accountingEntry.
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(),
                AccountEventEnum.Disbursement);

        if (!accountingEntry.isPresent()) {
            throw new BadRequestException("Account Event 'Disbursement' is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        } else if (accountingEntry.get().getDebitLedger() == null || accountingEntry.get().getDebitLedger().getGl() == null){
            throw new BadRequestException("Debit Ledger or Debit AccountNumber is missing in the " +
                    " accountingEntry for the loan product with Product ID [" + loan.getProductId() + "]");
        }

        // step4: api request to /postjournal endpoint to post customer journal
        String approverUsername = loanApprover.getUsername();
        CustomerJournalDto customerJournalDto = createCustomerJournalDtoObject(loan, accountingEntry.get().getDebitLedger().getGl(), approverUsername);

        ResponseEntity<JournalResponseBodyDto> customerJournalDtoResponse =
                customerJournalCreatorClient.createCustomerJournalEntry(customerJournalDto, accessToken);

        if (!customerJournalDtoResponse.getStatusCode().is2xxSuccessful()) {
            throw new InternalErrorException("An error occurred while trying post journal for " +
                    "loan account[ " + loan.getLoanAccount() + "]. Kindly contact systems administrator");
        }

        JournalResponseBodyDto customerJournalResponse = customerJournalDtoResponse.getBody();
        if (customerJournalResponse.isHasError()) {
            throw new BadRequestException("An error occurred while trying post journal for " +
                    "loan account[ " + loan.getLoanAccount() + "]. Error message: " + customerJournalResponse.getErrorMessage());
        }

        /* Post Execution steps */
        // Step1: update customer's loan : Fields (disbursement_account_ledger_id: {debitLedgerId},
        // applicationStage: {Approved/Performing}, approver/approvingbranch, approving date)

        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(
                loan, approverUsername, loanApprover.getId().toString());
        disburseLoanDetailsModel.setJournalPostingRequest(customerJournalDto.toString());
        disburseLoanDetailsModel.setJournalPostingResponse(customerJournalDtoResponse.toString());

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
                .creditAccountNumber(loan.getLoanAccount())
                .build();

        // We are creating a debit entry for the lender
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(loan.getPrincipal())
                .debitAccountNumber(debitAccountNumber)
                .build();

        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(approverUsername)
                .approvedBy(approverUsername)
                .postedBy(approverUsername)
                .currencyCode(loan.getCurrency())
                .approvedDate(LocalDateTime.now())
                .initiatedDate(LocalDateTime.now())
                .creditEntries(creditEntries)
                .debitEntries(debitEntries)
                .build();

        return customerJournalDto;
    }

    /**
     * creates the Loan-Details-Model Object that's required in the invoking method
     * for persisting into the database
     *
     * @param loan                 - the Loan Object
     * @param loanApproverUsername - the Loan approver's username
     * @param loanApproverId       - the Loan approver's Id
     * @return
     */
    public DisburseLoanDetailsModel createDisburseLoanDetailsModelObject(final LoanModel loan, final String loanApproverUsername,
                                                                         final String loanApproverId) {

        DisburseLoanDetailsModel disburseLoanDetailsModel = new DisburseLoanDetailsModel();
        disburseLoanDetailsModel.setLoanId(loan);
        disburseLoanDetailsModel.setApprovedBy(loanApproverUsername);
        disburseLoanDetailsModel.setDisbursementMethod(loan.getDisburseMethod().name());
        disburseLoanDetailsModel.setJournalPostingRequest("");
        disburseLoanDetailsModel.setJournalPostingResponse("");
        disburseLoanDetailsModel.setApprovedById(loanApproverUsername);
        disburseLoanDetailsModel.setCreatedBy(loanApproverUsername);
        disburseLoanDetailsModel.setCreatedById(loanApproverId);
        disburseLoanDetailsModel.setDateCreated(LocalDateTime.now());
        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        return disburseLoanDetailsModel;
    }
}
