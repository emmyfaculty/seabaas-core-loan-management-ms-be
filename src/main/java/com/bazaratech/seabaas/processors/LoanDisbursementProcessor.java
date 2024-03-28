package com.bazaratech.seabaas.processors;

import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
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
     * @param loan - the Loan Object
     * @param accessToken - the approver's accessToken
     * @param loanApprover - user dto object
     * @return
     */
    public boolean disburseLoanToCustomer(final LoanModel loan, final String accessToken,
                                          final UserDto loanApprover) {


        // step2: api request to fetch accounting entries from product endpoint:
        // get -> accountingEntry.
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        //step3: api request to accounting entry endpoint (pass: productId),
        // get -> debitLedgerId, debitLedgerName

        // step4: api request to /postjournal endpoint to post customer journal
        // post -> credit customer's account (amount), and debit the debitLedger
        String approverUsername = loanApprover.getUsername();

        ResponseEntity<CustomerJournalDto> customerJournalDtoResponse =
                customerJournalCreatorClient.createCustomerJournalEntry(createCustomerJournalDtoObject(loan, approverUsername), accessToken);

        if (!customerJournalDtoResponse.getStatusCode().is2xxSuccessful()) {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }

        CustomerJournalDto customerJournalResponse = customerJournalDtoResponse.getBody();

        /* Post Execution steps */
        // Step1: update customer's loan : Fields (disbursement_account_ledger_id: {debitLedgerId},
        // applicationStage: {Approved/Performing}, approver/approvingbranch, approving date)

        DisburseLoanDetailsModel disburseLoanDetailsModel = createDisburseLoanDetailsModelObject(loan, approverUsername, loanApprover.getId().toString());
        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        loan.setApplicationStage(LoanActivityState.PERFORMING);
        loan.setDisburseDate(getCurrentTimestamp());
        loan.setDisbursementAccountLedgerId("get from Account Entry");
        loan.setLastModifiedDate(getCurrentTimestamp());
        loan.setDisburseLoanDetailsCollection(disburseLoanDetailsModels);

        loanRepository.save(loan); // persist the updated loan.

        return true;
    }

    /**
     * creates journal request object required while posting the journal to /postJournal API
     * @param loan - the Loan Object
     * @param approverUsername - the loan approver's username
     * @return
     */
    public CustomerJournalDto createCustomerJournalDtoObject(final LoanModel loan, final String approverUsername) {

        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAmount(loan.getPrincipal())
                .creditAccountNumber(loan.getLoanAccount())
                .build();

        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAmount(loan.getPrincipal())
                .debitAccountNumber("") //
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
     * @param loan - the Loan Object
     * @param loanApproverUsername - the Loan approver's username
     * @param loanApproverId - the Loan approver's Id
     * @return
     */
    public DisburseLoanDetailsModel createDisburseLoanDetailsModelObject(final LoanModel loan, final String loanApproverUsername,
                                                                         final String loanApproverId) {

        DisburseLoanDetailsModel disburseLoanDetailsModel = new DisburseLoanDetailsModel();
        disburseLoanDetailsModel.setLoanId(loan);
        disburseLoanDetailsModel.setApprovedBy(loanApproverUsername);
        disburseLoanDetailsModel.setDisbursementMethod(loan.getDisburseMethod().name());
        disburseLoanDetailsModel.setJournalPostingRequest("");
        disburseLoanDetailsModel.setJourrnalPostingResponse("");
        disburseLoanDetailsModel.setApprovedById(loanApproverUsername);
        disburseLoanDetailsModel.setCreatedBy(loanApproverUsername);
        disburseLoanDetailsModel.setCreatedById(loanApproverId);
        disburseLoanDetailsModel.setDateCreated(LocalDateTime.now());
        Collection<DisburseLoanDetailsModel> disburseLoanDetailsModels = new HashSet<>();
        disburseLoanDetailsModels.add(disburseLoanDetailsModel);

        return disburseLoanDetailsModel;
    }
}
