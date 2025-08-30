package co.peerless.seabaas.services;

import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.dto.AccountingEntryDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.CustomRepaymentSummaryRequest;
import co.peerless.seabaas.dto.request.RepaymentRequestDto;
import co.peerless.seabaas.dto.request.SingleLoanRepaymentRequestDto;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.CustomRepaymentSummaryResponse;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.RepaymentDetailsModel;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.RepaymentDetailsRepository;
import co.peerless.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static co.peerless.seabaas.util.Constants.SYSTEM_NAME;
import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY_SYSTEM;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStampAt2AM;

@Service
@Slf4j
@RequiredArgsConstructor
public class RepaymentDetailsService {
    private final LoanRepository loanRepository;
    private final LoanDisbursementService loanDisbursementService;
    private final String CHANNEL_ID = "EOC_001";
    private final EODLoanRepaymentService eodLoanRepaymentService;
    private final ObjectMapper objectMapper;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final RepaymentDetailsRepository repaymentDetailsRepository;

    /**
     * Process a loan repayment by creating journal entries and triggering single loan repayment
     *
     * @param repaymentRequestDto The repayment request details
     * @return Response with status and message
     */
    public ResponseBodyWrapperDto<String> processLoanRepayment(RepaymentRequestDto repaymentRequestDto){

        try {
            log.info("Inside processLoanRepayment | Request payload: {}", objectMapper.writeValueAsString(repaymentRequestDto));

            //Todo: Save the request payload to database.
            //Todo: Fetch loan by loan account

            if(repaymentDetailsRepository.existsByRequestId(repaymentRequestDto.getRequestId())){
                log.info("RepaymentDetailsService | Request with ID {} already exists", repaymentRequestDto.getRequestId());
                throw new BadRequestException("Duplicate request ID. A request with this ID has already been processed.");
            }

            // Save the request payload to database
            RepaymentDetailsModel repaymentRequest = RepaymentDetailsModel.builder()
                    .requestId(repaymentRequestDto.getRequestId())
                    .repaymentAccount(repaymentRequestDto.getRepaymentAccount())
                    .amountFunded(repaymentRequestDto.getAmountFunded())
                    .debitAccount(repaymentRequestDto.getDebitAccount())
                    .loanAccount(repaymentRequestDto.getLoanAccount())
                    .loanId(repaymentRequestDto.getLoanId())
                    .scheduleId(repaymentRequestDto.getScheduleId())
                    .status("INITIATED")
                    .build();
            repaymentDetailsRepository.save(repaymentRequest);
            log.info("RepaymentDetailsService | Saved repayment request with ID: {}", repaymentRequest.getRequestId());

            LoanModel loan  = fetchLoanDetails(repaymentRequestDto.getLoanAccount());

            TransactionJournalDto transactionJournalDto = createJournalEntry(repaymentRequestDto, loan);
            log.info("RepaymentDetailsService | transaction journal request payload | {}",
                   objectMapper.writeValueAsString(transactionJournalDto));
            JournalResponseStatus response = postJournalEntry(transactionJournalDto);

            if(response.is_posting_success()){
                repaymentRequest.setStatus("PROCESSED");
                repaymentRequest.setProcessedDate(LocalDateTime.now());
                repaymentDetailsRepository.save(repaymentRequest);

                triggerSingleRepayment(String.valueOf(loan.getLoanId()));
                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan repayment processed successfully");
            }else{
                repaymentRequest.setStatus("FAILED");
                repaymentDetailsRepository.save(repaymentRequest);
                log.error("RepaymentDetailsService | Journal posting failed: {}", response);
                throw new InternalErrorException("Journal posting failed: " + response.getError_message());
            }
        }catch (Exception e){
            throw new InternalErrorException("RepaymentDetailsService |Error processing repayment: " + e.getMessage());
        }
    }

    private void triggerSingleRepayment(String loanId) {
        try {
            SingleLoanRepaymentRequestDto singleLoanRepaymentRequestDto = new SingleLoanRepaymentRequestDto(
                    UUID.fromString(loanId), LocalDate.now()
            );
            eodLoanRepaymentService.triggerIndividualLoanRepayment(singleLoanRepaymentRequestDto);
            log.info("RepaymentDetailsService| triggerSingleRepayment | Single loan repayment triggered for loan ID: {}", loanId);

        }catch (Exception e){
            log.error("Error triggering single loan repayment for loan ID: {}", loanId, e);
            throw new InternalErrorException("Error triggering single loan repayment: " + e.getMessage());
        }
    }

    private JournalResponseStatus postJournalEntry(TransactionJournalDto transactionJournalDto) {
        try {
            JournalResponseStatus journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
            log.info("RepaymentDetailsService | processed journal posting successfully | {}",
                    journalResponseStatus.getJournal_response_body());
            return journalResponseStatus;
        }catch (Exception e){
            log.error("RepaymentDetailsService  | Error processing  journal posting", e);
            throw e;
        }
    }
    private LoanModel fetchLoanDetails(String loanAccountNumber) {
        return loanRepository.findByLoanAccount(loanAccountNumber)
                .orElseThrow(() -> new NotFoundException("No loan record with loan account number: " + loanAccountNumber + " found"));
    }

    private TransactionJournalDto createJournalEntry(RepaymentRequestDto repaymentRequestDto, LoanModel loan) {
        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());
        Optional<AccountingEntryDto> accountingEntryOptional = CommonUtil.findAccountingEntryByEventName(
                productResponseDto.getResponseData().getAccountingEntries(),
                AccountEventEnum.DefaultDisbursementAccount);
        if (accountingEntryOptional.isEmpty()) {
            log.error("DefaultDisbursementAccount Accounting entry not found");
            throw new BadRequestException("DefaultDisbursementAccount Accounting entry not found");
        }
        AccountingEntryDto accountingEntry = accountingEntryOptional.get();

        //DebitAccount is defaultDisbursementAccount from product object
        accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
            if (ledger.getType().equalsIgnoreCase("Credit")) {
                TransactionJournalDto.DebitEntries debitEntry = TransactionJournalDto.DebitEntries.builder()
                        .debitAccountNumber(ledger.getAccountNumber())
                        .debitNarration(String.format("%s - Default Disbursement - Loan Product: %s - Loan Ref: %s",
                                AccountEventEnum.DefaultDisbursementAccount, loan.getProductName(),
                                loan.getLoanAccount()))
                        .debitAmount(repaymentRequestDto.getAmountFunded())
                        .build();
                debitEntries.add(debitEntry);
            }
        });

        //credit account is the repayment account from the loan object
        TransactionJournalDto.CreditEntries creditEntries = TransactionJournalDto.CreditEntries.builder()
                .creditAccountNumber(loan.getRepaymentAcct())
                .creditNarration(String.format("Loan Repayment - %s", repaymentRequestDto.getLoanAccount()))
                .creditAmount(repaymentRequestDto.getAmountFunded())
                .build();
        //transactionCategory should be System induced SI
        return TransactionJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(SYSTEM_NAME)
                .approvedBy(SYSTEM_NAME)
                .transactionCategory(TRANSACTION_CATEGORY_SYSTEM)
                .transactionSource(TRANSACTION_SOURCE)
                .transactionSubSource(TRANSACTION_SUBSOURCE)
                .initiatedByBranchCode(loan.getInitiatorBranch())
                .approvedByBranchCode(loan.getReviewerBranch())
                .thirdPartySource(SYSTEM_NAME)
                .currencyCode(loan.getCurrency())
                .approvedDate(getUTCDateTimeStampAt2AM())
                .initiatedDate(getUTCDateTimeStampAt2AM())
                .valueDate(LocalDate.now().toString())
                .loanContractId(repaymentRequestDto.getLoanAccount())
                .isFuture(false)
                .isCrossCurrency(false)
                .channelId(CHANNEL_ID)
                .creditEntries(List.of(creditEntries))
                .debitEntries(debitEntries)
                .build();
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}
