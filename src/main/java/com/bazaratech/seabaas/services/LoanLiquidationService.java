package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.LoanLiquidationRequestDto;
import com.bazaratech.seabaas.dto.request.LoanLiquidationReviewDto;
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
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import com.bazaratech.seabaas.repository.LoanRepository;
import org.modelmapper.ModelMapper;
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
    public static final String LIQUIDATION_REQUEST_AUTHORITY = "BOOK_LOAN_OR_LIQUIDATE_LOAN_OR_WRITE_OFF_LOAN";
    public static final String REVIEW_LIQUIDATION_REQUEST_AUTHORITY = "AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS";
    private final ModelMapper modelMapper;
    private JournalResponseStatus journalResponseStatus;
    Map<String, String> changedFields = new HashMap<>();

    @Transactional(rollbackOn = Exception.class)
    public ResponseBodyWrapperDto<String> requestFullLoanLiquidation(LoanLiquidationRequestDto loanLiquidationRequestDto, UserProfileDto userProfileDto,
                                                                     String token, HttpServletRequest httpServletRequest) {

        validateThatUserHasTheRightAuthority(userProfileDto, true);
        validatePendingApproval(loanLiquidationRequestDto, LiquidationEvent.FULL_LIQUIDATION);

        LoanModel loan = getLoan(loanLiquidationRequestDto.getLoanId());

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan);

        validateOutstandingBalance(loanOutstandingBalanceDto);

        validateThatPrepaymentAmountIsValid(loanLiquidationRequestDto.getPrepaymentAmount(), loanOutstandingBalanceDto.getTotalOutstandingAmountOwed(), LiquidationEvent.FULL_LIQUIDATION);

        //Validate that customer can pay off total Outstanding Amount
        validateThatCustomerCanLiquidateLoan(loan, loanOutstandingBalanceDto, token, loanLiquidationRequestDto.getPrepaymentAmount());

        LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanOutstandingBalanceDto, userProfileDto, loanLiquidationRequestDto,LiquidationEvent.FULL_LIQUIDATION);
        loanLiquidationRepository.save(liquidationModel);

        if (userProfileDto.getIs_superuser()) {

            LoanLiquidationReviewDto loanLiquidationReviewDto = new LoanLiquidationReviewDto();
            loanLiquidationReviewDto.setReviewStatus(LoanRequestReview.APPROVED);
            loanLiquidationReviewDto.setLoanLiquidationId(liquidationModel.getId());

           return automaticallyApproveLoanLiquidation(loanLiquidationReviewDto, userProfileDto, token, httpServletRequest, LiquidationEvent.FULL_LIQUIDATION);
        }

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationRequestDto)
                ,"",LocalDateTime.now(),"Request-loan-full-liquidation", changedFields.toString());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan Liquidation request created Successfully");
    }


    @Transactional(rollbackOn = Exception.class)
    public ResponseBodyWrapperDto<String> requestPartialLoanLiquidation(LoanLiquidationRequestDto loanLiquidationRequestDto, UserProfileDto userProfileDto,
                                                                        String token, HttpServletRequest httpServletRequest) {


        validateThatUserHasTheRightAuthority(userProfileDto, true);
        validatePendingApproval(loanLiquidationRequestDto, LiquidationEvent.PARTIAL_LIQUIDATION);

        LoanModel loan = getLoan(loanLiquidationRequestDto.getLoanId());

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan);

        validateOutstandingBalance(loanOutstandingBalanceDto);

        validateThatPrepaymentAmountIsValid(loanLiquidationRequestDto.getPrepaymentAmount(), loanOutstandingBalanceDto.getTotalOutstandingAmountOwed(), LiquidationEvent.PARTIAL_LIQUIDATION);

        //Validate that customer can pay off total Outstanding Amount
        validateThatCustomerCanLiquidateLoan(loan, loanOutstandingBalanceDto, token, loanLiquidationRequestDto.getPrepaymentAmount());

        LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanOutstandingBalanceDto, userProfileDto, loanLiquidationRequestDto, LiquidationEvent.PARTIAL_LIQUIDATION);
        loanLiquidationRepository.save(liquidationModel);

        if (userProfileDto.getIs_superuser()) {
            LoanLiquidationReviewDto loanLiquidationReviewDto = new LoanLiquidationReviewDto();
            loanLiquidationReviewDto.setReviewStatus(LoanRequestReview.APPROVED);
            loanLiquidationReviewDto.setLoanLiquidationId(liquidationModel.getId());

            return automaticallyApproveLoanLiquidation(loanLiquidationReviewDto, userProfileDto, token, httpServletRequest, LiquidationEvent.PARTIAL_LIQUIDATION);
        }

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationRequestDto)
                ,"",LocalDateTime.now(),"Request-loan-full-liquidation", changedFields.toString());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan Liquidation request created Successfully");
    }


    @Transactional(rollbackOn = Exception.class)
    public ResponseBodyWrapperDto<String> reviewFullLoanLiquidation(LoanLiquidationReviewDto loanLiquidationReviewDto, UserProfileDto userProfileDto,
                                                                    String token, HttpServletRequest httpServletRequest) {

        validateThatUserHasTheRightAuthority(userProfileDto, false);
        String responseMessage = "";
        LoanLiquidationModel loanLiquidationModel = getLoanLiquidationModel(loanLiquidationReviewDto.getLoanLiquidationId());

        LoanModel loan = getDisbursedLoan(loanLiquidationModel.getLoanId());

        loanLiquidationModel.setReviewedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        loanLiquidationModel.setReviewedByUserId(userProfileDto.getId());
        loanLiquidationModel.setDateReviewed(LocalDateTime.now());

        if (loanLiquidationReviewDto.getReviewStatus().equals(LoanRequestReview.REJECTED)) {
            loanLiquidationModel.setStatus(LiquidationStatus.DECLINED);
            loanLiquidationRepository.save(loanLiquidationModel);
            responseMessage = "Full Loan Prepayment request rejected.";

        } else if (loanLiquidationReviewDto.getReviewStatus().equals(LoanRequestReview.APPROVED)) {

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan);

            RepaidAmountsDto repaidAmountsDto = processPayment(loanOutstandingBalanceDto,loan, token, userProfileDto, httpServletRequest, false, loanLiquidationModel.getPrepaymentAmount());

            persistLoanRepaymentSchedule (loanOutstandingBalanceDto);

            loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
            loanLiquidationModel.setTotalPaidPrincipal(repaidAmountsDto.getRepaidPrincipal());
            loanLiquidationModel.setTotalPaidPenalty(repaidAmountsDto.getRepaidPenalty());
            loanLiquidationModel.setTotalPaidInterest(repaidAmountsDto.getRepaidInterest());

            loan.setStatus(LoanStatus.CLOSED_PAID_OFF);
            loanRepository.save(loan);
            responseMessage = "Full Loan Prepayment request approved.";
        }

        loanLiquidationRepository.save(loanLiquidationModel);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationReviewDto)
                ,"",LocalDateTime.now(),"Approve-loan-full-liquidation", changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseMessage);
    }


    @Transactional(rollbackOn = Exception.class)
    public ResponseBodyWrapperDto<String> reviewPartialLoanLiquidation(LoanLiquidationReviewDto loanLiquidationReviewDto, UserProfileDto userProfileDto,
                                                                       String token, HttpServletRequest httpServletRequest) {

        validateThatUserHasTheRightAuthority(userProfileDto, false);
        String responseMessage = "";
        LoanLiquidationModel loanLiquidationModel = getLoanLiquidationModel(loanLiquidationReviewDto.getLoanLiquidationId());

        LoanModel loan = getDisbursedLoan(loanLiquidationModel.getLoanId());

        loanLiquidationModel.setReviewedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
        loanLiquidationModel.setReviewedByUserId(userProfileDto.getId());
        loanLiquidationModel.setDateReviewed(LocalDateTime.now());

        if (loanLiquidationReviewDto.getReviewStatus().equals(LoanRequestReview.REJECTED)) {
            loanLiquidationModel.setStatus(LiquidationStatus.DECLINED);
            loanLiquidationRepository.save(loanLiquidationModel);
            responseMessage = "Partial Loan Prepayment request rejected.";

        } else if (loanLiquidationReviewDto.getReviewStatus().equals(LoanRequestReview.APPROVED)) {

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan);

            RepaidAmountsDto repaidAmountsDto = processPayment(loanOutstandingBalanceDto,loan, token, userProfileDto, httpServletRequest, true, loanLiquidationModel.getPrepaymentAmount());
            
            //Get a copy of LoanModel for generating repayment schedule
            LoanModel loanCopy = new LoanModel();
            modelMapper.map(loan,loanCopy);

            BigDecimal remainingOutstandingBal = BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed() - loanLiquidationModel.getPrepaymentAmount().doubleValue());
            loanCopy.setPrincipal(remainingOutstandingBal);
            loanCopy.setTenorValue(loanOutstandingBalanceDto.getRemainingTenorCount());
            loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanCopy, token, httpServletRequest, userProfileDto, true);

            loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
            loanLiquidationModel.setTotalPaidPrincipal(repaidAmountsDto.getRepaidPrincipal());
            loanLiquidationModel.setTotalPaidPenalty(repaidAmountsDto.getRepaidPenalty());
            loanLiquidationModel.setTotalPaidInterest(repaidAmountsDto.getRepaidInterest());

            responseMessage = "Partial Loan Prepayment request approved.";
        }

        loanLiquidationRepository.save(loanLiquidationModel);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationReviewDto)
                ,"",LocalDateTime.now(),"Approve-partial-full-liquidation", changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseMessage);
    }


    public ResponseBodyWrapperDto<Page<LoanLiquidationModel>> fetchAllLoanLiquidationRequest( int page, int size) {

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanLiquidationRepository.findAll(CommonUtil.pageable(page, size)));
    }

    public ResponseBodyWrapperDto<LoanOutstandingBalanceDto> fetchLoanOutstandingBalance(UUID loanId) {

        LoanModel  loan = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new LoanLiquidationException("Loan with loan id: " + loanId + "does not exist", HttpStatus.BAD_REQUEST));

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanOutstandingBalanceCalculator.calculate(loan));
    }

    private void validateThatUserHasTheRightAuthority(UserProfileDto userProfileDto, boolean isARequest) {

        if (userProfileDto.getIs_superuser()) {
            return;
        }

        if (isARequest) {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(LIQUIDATION_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        } else {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(REVIEW_LIQUIDATION_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        }

        throw new LoanLiquidationException("Access denied: insufficient permissions for this operation", HttpStatus.FORBIDDEN);
    }
    private LoanModel getDisbursedLoan(UUID loanId) {
        return loanRepository.findByLoanIdAndStatus(loanId, LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanLiquidationException("Loan has not been disbursed and as such cannot be liquidated", HttpStatus.BAD_REQUEST));
    }

    private LoanLiquidationModel getLoanLiquidationModel(UUID loanLiquidationId) {
        return loanLiquidationRepository.findByIdAndStatus(loanLiquidationId, LiquidationStatus.PENDING_APPROVAL)
                .orElseThrow(() -> new LoanLiquidationException("There is no full liquidation request pending for this loan", HttpStatus.BAD_REQUEST));
    }

    private void validatePendingApproval(LoanLiquidationRequestDto loanLiquidationRequestDto, LiquidationEvent loanLiquidationEvent ) {
        Optional<LoanLiquidationModel> loanLiquidationModel = loanLiquidationRepository
                .findByLoanIdAndStatusAndLiquidationEvent(loanLiquidationRequestDto.getLoanId(), LiquidationStatus.PENDING_APPROVAL, loanLiquidationEvent);

        if (loanLiquidationModel.isPresent()) {
            throw new LoanLiquidationException("A Full loan liquidation request for this loan is still pending approval", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateOutstandingBalance(LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        if (loanOutstandingBalanceDto.getTotalOutstandingAmountOwed() == 0.0) {
            throw new LoanLiquidationException("Customer has no outstanding loan amount", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateThatPrepaymentAmountIsValid(BigDecimal prepaymentAmount, double totalOutstandingBalance, LiquidationEvent liquidationEvent) {

        if (liquidationEvent.equals(LiquidationEvent.FULL_LIQUIDATION)) {

            if (prepaymentAmount.compareTo(BigDecimal.valueOf(totalOutstandingBalance)) != 0) {
                throw new LoanLiquidationException("Prepayment amount must be equal to the total outstanding balance", HttpStatus.BAD_REQUEST);
            }
        } else if (liquidationEvent.equals(LiquidationEvent.PARTIAL_LIQUIDATION)) {
            if (prepaymentAmount.compareTo(BigDecimal.valueOf(totalOutstandingBalance)) == 0) {
                throw new LoanLiquidationException("Prepayment amount is equal to outstanding balance. " +
                        "If your intention is full liquidation, kindly use the full liquidation process ", HttpStatus.BAD_REQUEST);
            } else if (prepaymentAmount.compareTo(BigDecimal.valueOf(totalOutstandingBalance)) > 0) {
                throw new LoanLiquidationException("Prepayment amount cannot be more the loan's total outstanding balance.", HttpStatus.BAD_REQUEST);
            }
        }
    }

    private LoanModel getLoan(UUID loanId) {
        return loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException(String.format("Loan with loanId: %s is not found.", loanId)));
    }


    private ResponseBodyWrapperDto<String> automaticallyApproveLoanLiquidation(LoanLiquidationReviewDto loanLiquidationReviewDto, UserProfileDto userProfileDto,
                                                                               String token, HttpServletRequest httpServletRequest, LiquidationEvent liquidationEvent) {

        if (liquidationEvent.equals(LiquidationEvent.FULL_LIQUIDATION)) {

            return reviewFullLoanLiquidation(loanLiquidationReviewDto, userProfileDto,
                    token, httpServletRequest);
        } else  {
            return reviewPartialLoanLiquidation(loanLiquidationReviewDto, userProfileDto,
                    token, httpServletRequest);
        }

    }


    private void validateThatCustomerCanLiquidateLoan(LoanModel loan, LoanOutstandingBalanceDto loanOutstandingBalanceDto, String accessToken, BigDecimal prepaymentAmount) {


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

        if (BigDecimal.valueOf(availableBalance).compareTo(prepaymentAmount) < 0) {
            throw new LoanLiquidationException("Customer has insufficient balance to liquidate loan", HttpStatus.BAD_REQUEST);
        }

        if (loanOutstandingBalanceDto.isAScheduledRepaymentDue()) {
            throw new LoanLiquidationException("Customer still has some scheduled repayments that have not been made", HttpStatus.BAD_REQUEST);
        } else if (loanOutstandingBalanceDto.isAScheduledRepaymentLate()) {
            throw new LoanLiquidationException("Customer still has some pending payments associated with the loan", HttpStatus.BAD_REQUEST);
        }
    }

    private LoanLiquidationModel buildLoanLiquidationModel(LoanModel loanModel, LoanOutstandingBalanceDto loanOutstandingBalanceDto,
                                                           UserProfileDto userProfileDto, LoanLiquidationRequestDto loanLiquidationRequestDto, LiquidationEvent liquidationEvent) {

        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LoanLiquidationModel loanLiquidationModel = new LoanLiquidationModel();
        loanLiquidationModel.setLoanId(loanModel.getLoanId());
        loanLiquidationModel.setLiquidationEvent(liquidationEvent);
        loanLiquidationModel.setCreatedBy(creatorFullName);
        loanLiquidationModel.setCreatedByUserId(userProfileDto.getId());
        loanLiquidationModel.setStatus(LiquidationStatus.PENDING_APPROVAL);
        loanLiquidationModel.setDateCreated(LocalDateTime.now());
        loanLiquidationModel.setPrincipal(loanModel.getPrincipal());
        loanLiquidationModel.setPrepaymentAmount(loanLiquidationRequestDto.getPrepaymentAmount());
        loanLiquidationModel.setAccruedPenalty(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalPenalty()));
        loanLiquidationModel.setAccruedInterest(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalInterestAccrued()));
        loanLiquidationModel.setOutstandingPrincipal(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalPrincipalOwed()));
        loanLiquidationModel.setReason(loanLiquidationRequestDto.getReason());
        loanLiquidationModel.setNotifyCustomer(loanLiquidationRequestDto.isShouldNotifyCustomer());
        loanLiquidationModel.setTotalOutstandingLoanAmount(BigDecimal.valueOf(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()));
        return loanLiquidationModel;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }


    private RepaidAmountsDto processPayment(LoanOutstandingBalanceDto loanOutstandingBalanceDto, LoanModel loan, String accessToken, UserProfileDto userProfileDto,
                                            HttpServletRequest httpServletRequest, boolean isPartialLoan, BigDecimal prepaymentAmount) {


        Double totalPenalty = loanOutstandingBalanceDto.getTotalPenalty();
        Double totalInterestAccrued = loanOutstandingBalanceDto.getTotalInterestAccrued();
        Double totalPrincipalOwed = loanOutstandingBalanceDto.getTotalPrincipalOwed();

        BigDecimal remainingPrepaymentAmount = prepaymentAmount;

        if (isPartialLoan) {
            totalPenalty = remainingPrepaymentAmount.min(BigDecimal.valueOf(totalPenalty)).doubleValue();
            remainingPrepaymentAmount = remainingPrepaymentAmount.subtract(BigDecimal.valueOf(totalPenalty)).max(BigDecimal.ZERO);

            totalInterestAccrued = remainingPrepaymentAmount.min(BigDecimal.valueOf(totalInterestAccrued)).doubleValue();
            remainingPrepaymentAmount = remainingPrepaymentAmount.subtract(BigDecimal.valueOf(totalInterestAccrued)).max(BigDecimal.ZERO);

            totalPrincipalOwed = remainingPrepaymentAmount.min(BigDecimal.valueOf(totalPrincipalOwed)).doubleValue();
        }

        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        String debitAccountNumber = loan.getRepaymentAcct();

        try {
            return postPaymentJournals(totalPenalty, totalInterestAccrued, totalPrincipalOwed, loan, accessToken, productResponseDto, debitAccountNumber);
        } catch (Exception ex) {
            handlePaymentError(ex, loan, accessToken, userProfileDto, httpServletRequest);
        }

        return new RepaidAmountsDto();
    }

    private RepaidAmountsDto postPaymentJournals(Double totalPenalty, Double totalInterestAccrued, Double totalPrincipalOwed,
                                     LoanModel loan, String accessToken, ProductResponseDto productResponseDto, String debitAccountNumber) {

        RepaidAmountsDto repaidAmountsDto = new RepaidAmountsDto();

        if (totalPenalty > 0.00) {
            postPaymentJournal("total outstanding penalty", totalPenalty, loan, accessToken, productResponseDto, debitAccountNumber, AccountEventEnum.PenaltyRepayment);
            repaidAmountsDto.setRepaidPenalty(BigDecimal.valueOf(totalPenalty));
        }

        if (totalInterestAccrued > 0.00) {
            postPaymentJournal("total outstanding interest", totalInterestAccrued, loan, accessToken, productResponseDto, debitAccountNumber, AccountEventEnum.InterestRepayment);
            repaidAmountsDto.setRepaidInterest(BigDecimal.valueOf(totalInterestAccrued));
        }

        if (totalPrincipalOwed > 0.00) {
            postPaymentJournal("total outstanding principal", totalPrincipalOwed, loan, accessToken, productResponseDto, debitAccountNumber, AccountEventEnum.PrincipalRepayment);
            repaidAmountsDto.setRepaidPrincipal(BigDecimal.valueOf(totalPrincipalOwed));
        }
        return repaidAmountsDto;
    }

    private void postPaymentJournal(String postingProcessName, Double amountPaid, LoanModel loan, String accessToken, ProductResponseDto productResponseDto,
                                    String debitAccountNumber, AccountEventEnum accountEventEnum) {

        try {
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(), accountEventEnum);

            CustomerJournalDto customerJournalDto = buildCustomerJournalDto(amountPaid, debitAccountNumber, accountingEntry, loan);
            journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);

            log.info("LoanLiquidationService | {} journal posted | {}", postingProcessName, journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("LoanLiquidationService | Error processing {} | {}", postingProcessName, amountPaid, e);
            throw e;
        }
    }

    private CustomerJournalDto buildCustomerJournalDto(Double amountPaid, String debitAccountNumber, AccountingEntryDto accountingEntry, LoanModel loan) {
        CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                .debitAccountNumber(debitAccountNumber)
                .debitNarration(String.format("%s | Loan ID [%s]", accountingEntry.getAccountEvent().name(), loan.getLoanId()))
                .debitAmount(amountPaid)
                .build();

        CustomerJournalDto.CreditEntries creditEntries = CustomerJournalDto.CreditEntries.builder()
                .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                .creditNarration(String.format("%s | Loan ID [%s]", accountingEntry.getAccountEvent().name(), loan.getLoanId()))
                .creditAmount(amountPaid)
                .build();

        return CustomerJournalDto.builder()
                .requestId(UUID.randomUUID().toString())
                .initiatedBy(loan.getCreatedBy())
                .approvedBy(loan.getReviewedBy())
                .transactionCategory(TRANSACTION_CATEGORY)
                .loanContractId(loan.getLoanId().toString())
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
    }

    private void handlePaymentError(Exception ex, LoanModel loan, String accessToken, UserProfileDto userProfileDto,
                                    HttpServletRequest httpServletRequest) {
        systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, accessToken, userProfileDto, httpServletRequest,
                String.valueOf(loan.getLoanId()), "", LocalDateTime.now(), "Approve-loan-restructuring", changedFields.toString());
        log.error("LoanLiquidationService | Error paying for loan ID [{}]", loan.getLoanId(), ex);
        String extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
        throw new LoanLiquidationException(String.format("Oops! We encountered an error while paying for this loan ID - %s", extraErrorMessage), HttpStatus.INTERNAL_SERVER_ERROR);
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

}
