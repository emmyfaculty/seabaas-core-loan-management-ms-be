package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.OutstandingBalPaidPerScheduleDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.LoanLiquidationException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanLiquidationModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.LoanLiquidationRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import com.bazaratech.seabaas.dto.request.LoanLiquidationDto;
import com.bazaratech.seabaas.repository.LoanRepository;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanLiquidationService {
    private final LoanRepository loanRepository;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final AccountRetrieverClient accountRetrieverClient;
    private final LoanLiquidationRepository loanLiquidationRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final LoanDisbursementService loanDisbursementService;
    private final TaxDetailRetriever taxDetailRetriever;
    private final RetrieveProductDetails productDetails;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    public static final String POSTED_TAX_AMOUNT = "tax";
    public static final String POSTED_CHARGE_AMOUNT = "charge";
    public static final String INTEREST_REPAYMENT = "Interest Repayment";
    public static final String PRINCIPAL_REPAYMENT = "Principal Repayment";
    private JournalResponseStatus journalResponseStatus;
    Map<String, String> changedFields = new HashMap<>();
    

    public ResponseBodyWrapperDto<String> requestFullLoanLiquidation(LoanLiquidationDto loanLiquidationDto, UserProfileDto userProfileDto,
                                                                     String token, HttpServletRequest httpServletRequest) {

        Optional<LoanLiquidationModel>  loanLiquidationModel = loanLiquidationRepository
                .findByLoanIdAndStatusAndLiquidationEvent(loanLiquidationDto.getLoanId(), LiquidationStatus.PENDING_APPROVAL, LiquidationEvent.FULL_LIQUIDATION);

        if (loanLiquidationModel.isPresent()) {
            throw new LoanLiquidationException("A Full loan liquidation request for this loan is still pending approval", HttpStatus.BAD_REQUEST);
        }

        LoanModel loan = loanRepository.findById(loanLiquidationDto.getLoanId())
                .orElseThrow(() -> new NotFoundException(String.format("Loan with loanId: %s is not found.", loanLiquidationDto.getLoanId())));

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan);

        if (loanOutstandingBalanceDto.getTotalOutstandingAmountOwed() == 0.0) {
            throw new LoanLiquidationException("Customer has no outstanding loan amount", HttpStatus.BAD_REQUEST);
        }

        //Validate that customer can pay off total Outstanding Amount
        validateThatCustomerCanLiquidateLoan(loan, loanOutstandingBalanceDto.getTotalOutstandingAmountOwed(), token);

        LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanOutstandingBalanceDto, userProfileDto, loanLiquidationDto);
        loanLiquidationRepository.save(liquidationModel);

        if (userProfileDto.getIs_superuser()) {
           return automaticallyApproveLoanLiquidation(liquidationModel.getId(), userProfileDto, token, httpServletRequest);
        }

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationDto)
                ,"",LocalDateTime.now(),"Request-loan-full-liquidation", changedFields.toString());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan Liquidation request created Successfully");
    }



    public ResponseBodyWrapperDto<String> approveFullLoanLiquidation(UUID loanLiquidationId, UserProfileDto userProfileDto,
                                                                     String token, HttpServletRequest httpServletRequest) {

        Optional<LoanLiquidationModel>  loanLiquidationModelOptional = loanLiquidationRepository.findByIdAndStatus(loanLiquidationId, LiquidationStatus.PENDING_APPROVAL);

        if (loanLiquidationModelOptional.isEmpty()) {
            throw new LoanLiquidationException("There is no full liquidation request pending for this loan", HttpStatus.BAD_REQUEST);
        }

        LoanLiquidationModel loanLiquidationModel = loanLiquidationModelOptional.get();

        LoanModel  loan = loanRepository.findByLoanIdAndStatus(loanLiquidationModel.getLoanId(), LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanLiquidationException("Loan has not been disbursed and as such cannot be liquidated", HttpStatus.BAD_REQUEST));


        //TODO: This process should be allowed to expire. This way if an approval takes long, a customer won't be double debited

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan);

        processPayment(loanOutstandingBalanceDto,loan, token, userProfileDto, httpServletRequest);

        persistLoanRepaymentSchedule (loanOutstandingBalanceDto);

        loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
        loanLiquidationModel.setApprovedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        loanLiquidationModel.setApprovedByUserId(userProfileDto.getId());
        loanLiquidationModel.setTotalPaidPrincipal(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalPrincipalOwed()));
        loanLiquidationModel.setTotalPaidPenalty(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalPenalty()));
        loanLiquidationModel.setTotalPaidInterest(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalInterestOwed()));

        loanLiquidationRepository.save(loanLiquidationModel);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationId)
                ,"",LocalDateTime.now(),"Approve-loan-full-liquidation", changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan Liquidation approved and processed.");
    }


    public ResponseBodyWrapperDto<Page<LoanLiquidationModel>> fetchAllLoanLiquidationRequest( int page, int size) {

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanLiquidationRepository.findAll(CommonUtil.pageable(page, size)));
    }

    public ResponseBodyWrapperDto<LoanOutstandingBalanceDto> fetchLoanOutstandingBalance(UUID loanId) {

        LoanModel  loan = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new LoanLiquidationException("Loan with loan id: " + loanId + "does not exist", HttpStatus.BAD_REQUEST));

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanOutstandingBalanceCalculator.calculate(loan));
    }


    private ResponseBodyWrapperDto<String> automaticallyApproveLoanLiquidation(UUID loanLiquidationId, UserProfileDto userProfileDto,
                                                                               String token, HttpServletRequest httpServletRequest) {
        return approveFullLoanLiquidation(loanLiquidationId, userProfileDto,
                token, httpServletRequest);

    }


    private void validateThatCustomerCanLiquidateLoan(LoanModel loan, Double totalOutstandingLoanAmount, String accessToken) {

        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                .fetchAccountDetails(loan.getRepaymentAcct(), CommonUtil.prependBearerToAccessToken(accessToken));


        double clearedBalance = Optional.ofNullable(accountDetails.getBody())
                .map(body -> body.getValue().getClearedBalance())
                .orElseThrow(() -> new LoanLiquidationException("Invalid account balance", HttpStatus.BAD_REQUEST));

        if (clearedBalance < 1) {
            throw new LoanLiquidationException("Invalid account balance", HttpStatus.BAD_REQUEST);
        }

        double minBalance = Optional.ofNullable(accountDetails.getBody())
                .map(body -> body.getValue().getMinBalance())
                .orElse(0.0);

        double availableBalance = clearedBalance - minBalance;

        if (availableBalance < totalOutstandingLoanAmount) {
            throw new LoanLiquidationException("Customer has insufficient balance to liquidate loan", HttpStatus.BAD_REQUEST);
        }
    }

    private LoanLiquidationModel buildLoanLiquidationModel(LoanModel loanModel, LoanOutstandingBalanceDto loanOutstandingBalanceDto,
                                                           UserProfileDto userProfileDto, LoanLiquidationDto loanLiquidationDto) {

        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LoanLiquidationModel loanLiquidationModel = new LoanLiquidationModel();
        loanLiquidationModel.setLoanId(loanModel.getLoanId());
        loanLiquidationModel.setLiquidationEvent(LiquidationEvent.FULL_LIQUIDATION);
        loanLiquidationModel.setCreatedBy(creatorFullName);
        loanLiquidationModel.setCreatedByUserId(userProfileDto.getId());
        loanLiquidationModel.setStatus(LiquidationStatus.PENDING_APPROVAL);
        loanLiquidationModel.setDateCreated(LocalDateTime.now());
        loanLiquidationModel.setPrincipal(loanModel.getPrincipal());
        loanLiquidationModel.setTotalPaidInterest(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalInterestAccrued()));
        loanLiquidationModel.setTotalPaidPrincipal(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalPrincipalOwed()));
        loanLiquidationModel.setTotalPaidPenalty(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalPenalty()));
        loanLiquidationModel.setReason(loanLiquidationDto.getReason());
        loanLiquidationModel.setNotifyCustomer(loanLiquidationDto.isShouldNotifyCustomer());
        loanLiquidationModel.setTotalOutstandingLoanAmount(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()));
        return loanLiquidationModel;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }


    private void processPayment(LoanOutstandingBalanceDto loanOutstandingBalanceDto, LoanModel loan, String accessToken, UserProfileDto userProfileDto,
                                HttpServletRequest httpServletRequest) {

        Double totalPenalty = loanOutstandingBalanceDto.getTotalPenalty();
        Double totalInterestAccrued = loanOutstandingBalanceDto.getTotalInterestAccrued();
        Double totalPrincipalOwed = loanOutstandingBalanceDto.getTotalPrincipalOwed();

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);


        String debitAccountNumber = loan.getRepaymentAcct();

        String extraErrorMessage ;
        String postingProcessName = "";

        try {

            if (totalPenalty > 0) {
                postingProcessName = "total outstanding penalty";
                postPenaltyPaymentJournal(loan, totalPenalty, accessToken, productResponseDto, debitAccountNumber);
            }

            if (totalInterestAccrued > 0.00) {
                postingProcessName = "total outstanding interest";
                postInterestPaymentJournal(loan, totalInterestAccrued, accessToken, productResponseDto, debitAccountNumber);
            }

            if (totalPrincipalOwed > 0.00) {
                postingProcessName = "total outstanding principal";
                postPrincialPaymentJournal(loan, totalPrincipalOwed, accessToken, productResponseDto, debitAccountNumber);
            }

        } catch (Exception ex) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,accessToken,userProfileDto,httpServletRequest, String.valueOf(loan.getLoanId())
                    ,"",LocalDateTime.now(),"Approve-loan-restructuring",changedFields.toString());
            log.error("LoanLiquidationService | Error paying " + postingProcessName + " for loan ID ["
                    + loan.getLoanId() + "]", ex);
            extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
            throw new LoanLiquidationException(String.format("Oops! We encountered an error while paying %s for this loan ID - %s", postingProcessName,  extraErrorMessage), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private void persistLoanRepaymentSchedule (LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        for (LoanRepaymentScheduleModel model : loanOutstandingBalanceDto.getLoanRepaymentSchedule()) {
            for(OutstandingBalPaidPerScheduleDto obpps : loanOutstandingBalanceDto.getBalPaidPerScheduleDtoList()) {
                if (model.getId().equals(obpps.getScheduleId())) {
                    model.setTotalAmountPaid(obpps.getTotalAmountPaid());
                    model.setInterestPaid(obpps.getInterestPaid());
                    model.setPrincipalPaid(obpps.getPrincipalPaid());
                    model.setPaymentStatus(obpps.getPaymentStatus());
                    break;
                }
            }

        }
        loanRepaymentScheduleRepository.saveAll(loanOutstandingBalanceDto.getLoanRepaymentSchedule());

    }

    private void postInterestPaymentJournal(LoanModel loan, Double amountPaid, String accessToken, ProductResponseDto productResponseDto, String debitAccountNumber) {

        log.info("LoanLiquidationService | Processing full loan liquidation interest payment for Approver branch [{}]",
                loan.getReviewerBranch());

        try {
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(debitAccountNumber)
                    .debitNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("LoanLiquidationService | Interest payment journal posted | {}",
                    journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("LoanLiquidationService | Error processing interest payment | " + amountPaid + " ", e);
            throw e;
        }

    }

    private void postPrincialPaymentJournal(LoanModel loan, Double amountPaid, String accessToken, ProductResponseDto productResponseDto, String debitAccountNumber) {
        try {
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PrincipalRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(debitAccountNumber)
                    .debitNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("LoanLiquidationService | principal payment journal posted | {}",
                    journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("LoanLiquidationService | Error processing principal payment | " + amountPaid + " ", e);
            throw e;
        }

    }


    private void postPenaltyPaymentJournal(LoanModel loan, Double penalty, String accessToken, ProductResponseDto productResponseDto, String debitAccountNumber) {

        try {

            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PenaltyRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(debitAccountNumber)
                    .debitNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(penalty)
                    .build();

            CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(penalty)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("LoanLiquidationService | Penalty accrual journal posted | {}", response);
        } catch (Exception e) {
            log.error("LoanLiquidationService | Error processing penalty accrual | " + penalty + " ", e);
            throw e;
        }
    }


}
