package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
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
import static com.bazaratech.seabaas.constants.Constants.SYSTEM_NAME;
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
    public static final String POSTED_TAX_AMOUNT = "tax";
    public static final String POSTED_CHARGE_AMOUNT = "charge";
    public static final String INTEREST_REPAYMENT = "Interest Repayment";
    public static final String PRINCIPAL_REPAYMENT = "Principal Repayment";
    private JournalResponseStatus journalResponseStatus;
    

    public ResponseBodyWrapperDto<String> requestFullLoanLiquidation(LoanLiquidationDto loanLiquidationDto, UserProfileDto userProfileDto,
                                                                     String token, HttpServletRequest httpServletRequest) {

        Optional<LoanLiquidationModel>  loanLiquidationModel = loanLiquidationRepository
                .findByLoanIdAndStatusAndLiquidationEvent(loanLiquidationDto.getLoanId(), LiquidationStatus.PENDING_APPROVAL, LiquidationEvent.FULL_LIQUIDATION);

        if (loanLiquidationModel.isPresent()) {
            throw new LoanLiquidationException("A Full loan liquidation request for this loan is still pending approval", HttpStatus.BAD_REQUEST);
        }

        LoanModel loan = loanRepository.findById(loanLiquidationDto.getLoanId())
                .orElseThrow(() -> new NotFoundException(String.format("Loan with loanId: %s is not found.", loanLiquidationDto.getLoanId())));

        LoanRepaymentScheduleResponseDto loanRepaymentDetail = loanRepaymentScheduleService.generateLoanRepaymentDetails(loan);

        if (loanRepaymentDetail.getTotalOutstandingLoanAmount() == 0.0) {
            throw new LoanLiquidationException("Customer has no outstanding loan amount", HttpStatus.BAD_REQUEST);
        }

        //Validate that customer can pay off total Outstanding Amount
        validateThatCustomerCanLiquidateLoan(loan, loanRepaymentDetail.getTotalOutstandingLoanAmount());

        LoanLiquidationModel liquidationModel = buildLoanLiquidationModel(loan, loanRepaymentDetail, userProfileDto, loanLiquidationDto);
        loanLiquidationRepository.save(liquidationModel);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationDto)
                ,"",LocalDateTime.now(),"Request-loan-full-liquidation");

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan Liquidation request created Successfully");
    }


    public ResponseBodyWrapperDto<String> approveFullLoanLiquidation(UUID loanLiquidationId, UserProfileDto userProfileDto,
                                                                     String token, HttpServletRequest httpServletRequest) {

        Optional<LoanLiquidationModel>  loanLiquidationModel = loanLiquidationRepository.findByIdAndStatus(loanLiquidationId, LiquidationStatus.PENDING_APPROVAL);

        if (loanLiquidationModel.isEmpty()) {
            throw new LoanLiquidationException("There is no full liquidation request pending for this loan", HttpStatus.BAD_REQUEST);
        }

        LoanModel  loan = loanRepository.findByLoanIdAndStatus(loanLiquidationModel.get().getLoanId(), LoanStatus.DISBURSED)
                .orElseThrow(() -> new LoanLiquidationException("Loan cannot be liquidated", HttpStatus.BAD_REQUEST));


        //TODO: This process should be allowed to expire. This way if an approval takes long, a customer won't be double debited


        processRepayment(loan, token, loanLiquidationModel.get(), userProfileDto, token, httpServletRequest);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationId)
                ,"",LocalDateTime.now(),"Approve-loan-full-liquidation");
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Loan Liquidation approved and processed.");
    }


    public ResponseBodyWrapperDto<Page<LoanLiquidationModel>> fetchAllLoanLiquidationRequest( int page, int size) {

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanLiquidationRepository.findAll(CommonUtil.pageable(page, size)));
    }


    private void validateThatCustomerCanLiquidateLoan(LoanModel loan, Double totaloutstandingLoanAmount) {

        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                .fetchAccountDetails(loan.getRepaymentAcct());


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

        if (availableBalance < totaloutstandingLoanAmount) {
            throw new LoanLiquidationException("Customer has insufficient balance to liquidate loan", HttpStatus.BAD_REQUEST);
        }
    }

    private LoanLiquidationModel buildLoanLiquidationModel(LoanModel loanModel, LoanRepaymentScheduleResponseDto loanRepaymentDetail,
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
        loanLiquidationModel.setTotalPaidFees(BigDecimal.valueOf(loanRepaymentDetail.getTotalPaidFees()));
        loanLiquidationModel.setTotalPaidInterest(BigDecimal.valueOf(loanRepaymentDetail.getTotalPaidInterest()));
        loanLiquidationModel.setTotalPaidPrincipal(BigDecimal.valueOf(loanRepaymentDetail.getTotalPaidPrincipal()));
        loanLiquidationModel.setReason(loanLiquidationDto.getReason());
        loanLiquidationModel.setNotifyCustomer(loanLiquidationDto.isShouldNotifyCustomer());
        loanLiquidationModel.setTotalOutstandingLoanAmount(BigDecimal.valueOf(loanRepaymentDetail.getTotalOutstandingLoanAmount()));
        return loanLiquidationModel;
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }




    private void processRepayment(LoanModel loan, String accessToken,
                                  LoanLiquidationModel loanLiquidationModel, UserProfileDto userProfileDto, String token, HttpServletRequest httpServletRequest) {

        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanId(loan.getLoanId());

        HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap = new HashMap<>();
        HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap = new HashMap<>();

        Double totalOutstandingAmountOwed;

        Double totalInterestOwed = 0.00;
        Double totalInterestAccrued = 0.00;
        Double totalPrincipalOwed = 0.00;

        Double totalFeesAndTaxesOwed = 0.00;
        Double totalPenalty = 0.00;

        //TODO: Needs to be refactored wih the method in the EOD service to have just one service that can solve all problems
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);
        for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedule) {

            if (schedule.getPaymentStatus() != LoanRepaymentStatus.PAID) {
                    Double totalInterestOwedPerSchedule = schedule.getInterest();
                    Double totalPrincipalOwedPerSchedule = schedule.getPrincipal();

                    Double totalChargesOwedPerSchedule;
                    Double totalInterestAccruedPerSchedule = schedule.getInterestAccrued();
                    Double totalPenaltyPerSchedule;
                    Double totalTaxesOwedPerSchedule;
                    Map<String, Double> postedTaxChargeResultMap = new HashMap<>();

                if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                    totalInterestOwedPerSchedule = schedule.getInterest() - schedule.getInterestPaid();
                    totalPrincipalOwedPerSchedule = schedule.getPrincipal() - schedule.getPrincipalPaid();
                }

                try {
                    if (totalInterestOwedPerSchedule > 0) {
                        postInterestOrPrincipalRepaymentTaxToJournal(postedTaxChargeResultMap, loan, taxResponsesCacheMap, totalInterestOwedPerSchedule, INTEREST_REPAYMENT, schedule.getCreatedBy(), productResponseDto, accessToken, false);
                        postInterestOrPrincipalChargesToJournal(postedTaxChargeResultMap, loan, chargeResponseCacheMap, productResponseDto, totalInterestOwedPerSchedule, INTEREST_REPAYMENT, schedule.getCreatedBy(), accessToken, false);
                    }
                    if (totalPrincipalOwedPerSchedule > 0) {
                        postInterestOrPrincipalRepaymentTaxToJournal(postedTaxChargeResultMap, loan, taxResponsesCacheMap, totalPrincipalOwedPerSchedule, PRINCIPAL_REPAYMENT, schedule.getCreatedBy(), productResponseDto, accessToken, false);
                        postInterestOrPrincipalChargesToJournal(postedTaxChargeResultMap, loan, chargeResponseCacheMap, productResponseDto, totalPrincipalOwedPerSchedule, PRINCIPAL_REPAYMENT, schedule.getCreatedBy(), accessToken, false);
                    }
                    if (postedTaxChargeResultMap.get(POSTED_TAX_AMOUNT) > 0) {
                        schedule.setTaxesPaid(postedTaxChargeResultMap.get(POSTED_TAX_AMOUNT));
                        schedule.setTaxes(postedTaxChargeResultMap.get(POSTED_TAX_AMOUNT));
                    }
                    if (postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT) > 0) {
                        schedule.setFeesPaid(postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT));
                        schedule.setFees(postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT));
                    }

                    totalChargesOwedPerSchedule = schedule.getFees();
                    totalTaxesOwedPerSchedule = schedule.getTaxes();

                } catch (Exception ex) {
                    systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationModel.getId())
                            ,"",LocalDateTime.now(),"Approve-loan-full-liquidation");
                    throw new LoanLiquidationException(ex.getMessage(), HttpStatus.BAD_REQUEST);
                }

                if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                    totalChargesOwedPerSchedule = schedule.getFees() - schedule.getFeesPaid();
                    totalTaxesOwedPerSchedule = schedule.getTaxes() - schedule.getTaxesPaid();
                    Double interestAccrued = schedule.getInterestAccrued() == null ? 0.00 : schedule.getInterestAccrued();
                    Double interestPaid = schedule.getInterestPaid() == null ? 0.00 : schedule.getInterestPaid();
                    totalInterestAccruedPerSchedule = interestAccrued - interestPaid;
                }

                totalInterestAccrued += totalInterestAccruedPerSchedule;
                totalFeesAndTaxesOwed += (totalChargesOwedPerSchedule + totalTaxesOwedPerSchedule);

                    if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {
                        totalPenaltyPerSchedule = schedule.getPenalty() - schedule.getPenaltyPaid();
                        totalPenalty += totalPenaltyPerSchedule;
                    }

                    totalInterestOwed += totalInterestOwedPerSchedule;
                    totalPrincipalOwed += totalPrincipalOwedPerSchedule;

                    //This needs to be reviewed
                    schedule.setTotalAmountPaid(schedule.getPrincipal() + totalInterestAccruedPerSchedule);
                    schedule.setInterestPaid(totalInterestAccruedPerSchedule);
                    schedule.setPrincipalPaid(schedule.getPrincipal());
                    //Note that this has not been saved yet
                    schedule.setPaymentStatus(LoanRepaymentStatus.PAID);

            }
        }


        //Post money to journals
        totalOutstandingAmountOwed = totalInterestAccrued + totalPrincipalOwed + totalFeesAndTaxesOwed + totalPenalty;
        validateThatCustomerCanLiquidateLoan(loan, totalOutstandingAmountOwed);
        String extraErrorMessage ;
        String postingProcessName = "";

        try {
            if (totalInterestOwed > 0.00) {
                postingProcessName = "total tax on interest";
                postInterestOrPrincipalRepaymentTaxToJournal(new HashMap<>(), loan, taxResponsesCacheMap, totalInterestOwed, INTEREST_REPAYMENT,
                        loan.getCreatedBy(), productResponseDto, accessToken, true);

                postingProcessName = "total charges on interest";
                postInterestOrPrincipalChargesToJournal(new HashMap<>(), loan, chargeResponseCacheMap, productResponseDto,  totalInterestOwed, INTEREST_REPAYMENT,
                        loan.getCreatedBy(), accessToken, true);

            }

            if (totalPrincipalOwed > 0.00) {

                postingProcessName = "total tax on principal";
                postInterestOrPrincipalRepaymentTaxToJournal(new HashMap<>(), loan, taxResponsesCacheMap, totalPrincipalOwed, PRINCIPAL_REPAYMENT,
                        loan.getCreatedBy(), productResponseDto, accessToken, true);


                postingProcessName = "total charges on principal";
                postInterestOrPrincipalChargesToJournal(new HashMap<>(), loan, chargeResponseCacheMap, productResponseDto,  totalPrincipalOwed, PRINCIPAL_REPAYMENT,
                        loan.getCreatedBy(), accessToken, true);
            }


            if (totalPenalty > 0) {
                postingProcessName = "total outstanding penalty";
                postPenaltyPaymentJournal(loan, totalPenalty, accessToken);
            }

            if (totalInterestAccrued > 0.00) {
                postingProcessName = "total outstanding interest";
                postInterestPaymentJournal(loan, totalInterestAccrued, accessToken);
            }

            if (totalPrincipalOwed > 0.00) {
                postingProcessName = "total outstanding principal";
                postPrincialPaymentJournal(loan, totalPrincipalOwed, accessToken);
            }

            loanRepaymentScheduleRepository.saveAll(loanRepaymentSchedule);
            loanLiquidationModel.setStatus(LiquidationStatus.APPROVED);
            loanLiquidationModel.setApprovedBy(String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname()));
            loanLiquidationModel.setApprovedByUserId(userProfileDto.getId());
            loanLiquidationModel.setTotalPaidPrincipal(BigDecimal.valueOf(totalPrincipalOwed));
            loanLiquidationModel.setTotalPaidPenalty(BigDecimal.valueOf(totalPenalty));
            loanLiquidationModel.setTotalPaidInterest(BigDecimal.valueOf(totalInterestAccrued));
            loanLiquidationModel.setTotalPaidFees(BigDecimal.valueOf(totalFeesAndTaxesOwed));

            loanLiquidationRepository.save(loanLiquidationModel);

        } catch (Exception ex) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfileDto,httpServletRequest, new Gson().toJson(loanLiquidationModel.getId())
                    ,"",LocalDateTime.now(),"Approve-loan-full-liquidation");
            log.error("LoanLiquidationService | Error paying " + postingProcessName + " for loan ID ["
                    + loan.getLoanId() + "]", ex);
            extraErrorMessage = ex.getMessage().substring(ex.getMessage().lastIndexOf(":") + 1);
            throw new LoanLiquidationException(String.format("Oops! We encountered an error while paying %s for this loan ID - %s", postingProcessName,  extraErrorMessage), HttpStatus.INTERNAL_SERVER_ERROR);
        }


    }


    public Map<String, Double> postInterestOrPrincipalRepaymentTaxToJournal(Map<String, Double> postedTaxChargeResultMap, LoanModel loan, HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap, final Double amount, String eventName,
                                                                            String createdBy, final ProductResponseDto productResponseDto,
                                                                            final String accessToken, boolean isACalculateTaxAndPostRequest) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  for interest repayment
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .forEach((tax) -> {

                            TaxResponseBodyDto taxResponseBodyDto = taxResponsesCacheMap.get(tax.getEventId());

                            if (taxResponseBodyDto == null) {
                                taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), loanDisbursementService.prependBearerToAccessToken(accessToken));
                                taxResponsesCacheMap.put(tax.getEventId(), taxResponseBodyDto);
                            }

                            double taxAmt = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                            postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_TAX_AMOUNT, 0.00) + taxAmt);

                            // If totalPayableTax is > 0 then create a journal
                            if (taxAmt > 0 && isACalculateTaxAndPostRequest) {
                                String currency = taxResponseBodyDto.getData().getCurrency();
                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(taxAmt)
                                        .creditNarration(eventName +" | "+ tax.getChargeName() +" | for loan repayment loan ID [" + loan.getLoanId() +"]")
                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                        .build();

                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(taxAmt)
                                        .debitNarration(eventName +" | "+ tax.getChargeName())
                                        .debitAccountNumber(loan.getDisburseAcct())
                                        .build();

                                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(createdBy)
                                        .approvedBy(loan.getReviewedBy())
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(currency)
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .creditEntries(List.of(taxCreditEntry))
                                        .debitEntries(List.of(taxDebitEntry))
                                        .build();
                                loanDisbursementService.postJournalEntry(customerJournalDto);
                            }
                        });
            }
        }
        return postedTaxChargeResultMap;
    }


    public Map<String, Double> postInterestOrPrincipalChargesToJournal(Map<String, Double> postedTaxChargeResultMap, final LoanModel loan, HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap, final ProductResponseDto productResponseDto, Double amount,
                                                                       String eventName,  String createdBy, final String accessToken, boolean isACalculateChargesAndPostRequest) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .forEach((charge) -> {

                            ChargeResponseBodyDto chargeResponseBodyDto = chargeResponseCacheMap.get(charge.getEventId());

                            if (chargeResponseBodyDto == null) {
                                chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), loanDisbursementService.prependBearerToAccessToken(accessToken));
                                chargeResponseCacheMap.put(charge.getEventId(), chargeResponseBodyDto);
                            }


                            Double totalPayableCharge = loanDisbursementService.calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), amount);

                            postedTaxChargeResultMap.put(POSTED_CHARGE_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_CHARGE_AMOUNT, 0.00) + totalPayableCharge);

                            // If charge is > 0 then create a journal for the charge
                            if (totalPayableCharge > 0 && isACalculateChargesAndPostRequest) {
                                String currency = chargeResponseBodyDto.getData().getCurrency();
                                CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(totalPayableCharge)
                                        .creditNarration(eventName + " | "+ charge.getChargeName() +" | for loan repayment loan ID [" + loan.getLoanId() +"]")
                                        .creditAccountNumber(chargeResponseBodyDto.getData().getCharge_impacted_ledgers().get(0).getLedger_code())
                                        .build();

                                // create debit entry - that will later be posted to the journal
                                CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(totalPayableCharge)
                                        .debitNarration(eventName +" | "+ charge.getChargeName())
                                        .debitAccountNumber(loan.getDisburseAcct())
                                        .build();

                                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(createdBy)
                                        .approvedBy(loan.getReviewedBy())
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(currency)
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .creditEntries(List.of(chargeCreditEntry))
                                        .debitEntries(List.of(chargeDebitEntry))
                                        .build();
                                loanDisbursementService.postJournalEntry(customerJournalDto);

                                // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                        .forEach((applicableTax) -> {

                                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), loanDisbursementService.prependBearerToAccessToken(accessToken));
                                            Double totalPayableTax = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);
                                            postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_TAX_AMOUNT, 0.00) + totalPayableTax);

                                            if (totalPayableTax > 0) {
                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                                        .creditAmount(totalPayableTax)
                                                        .creditNarration(eventName + " | Tax charged on "+ charge.getChargeName() +" | for loan ID [" + loan.getLoanId() +"]")
                                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                                        .build();

                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                                        .debitAmount(totalPayableTax)
                                                        .debitNarration(eventName + " | Tax charged on "+ charge.getChargeName())
                                                        .debitAccountNumber(loan.getDisburseAcct())
                                                        .build();

                                                CustomerJournalDto customerTaxJournalDto = CustomerJournalDto.builder()
                                                        .requestId(UUID.randomUUID().toString())
                                                        .initiatedBy(createdBy)
                                                        .approvedBy(loan.getReviewedBy())
                                                        .transactionCategory(TRANSACTION_CATEGORY)
                                                        .transactionSource(TRANSACTION_SOURCE)
                                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                                        .approvedByBranchCode(loan.getReviewerBranch())
                                                        .thirdPartySource(SYSTEM_NAME)
                                                        .currencyCode(currency)
                                                        .approvedDate(getUTCDateTimeStamp())
                                                        .initiatedDate(getUTCDateTimeStamp())
                                                        .valueDate(getUTCDateTimeStamp())
                                                        .creditEntries(List.of(taxCreditEntry))
                                                        .debitEntries(List.of(taxDebitEntry))
                                                        .build();
                                                loanDisbursementService.postJournalEntry(customerTaxJournalDto);
                                            }
                                        });
                            }
                        });
            }
        }
        return postedTaxChargeResultMap;
    }


    private void postInterestPaymentJournal(LoanModel loan, Double amountPaid, String accessToken) {

        log.info("LoanLiquidationService | Processing full loan liquidation interest payment for Approver branch [{}]",
                loan.getReviewerBranch());

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    accessToken);

            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(loan.getRepaymentAcct())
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

    private void postPrincialPaymentJournal(LoanModel loan, Double amountPaid, String accessToken) {
        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    accessToken);
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PrincipalRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(loan.getRepaymentAcct())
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


    private void postPenaltyPaymentJournal(LoanModel loan, Double penalty, String accessToken) {

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    accessToken);
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PenaltyRepayment);

            CustomerJournalDto.DebitEntries debitEntries = CustomerJournalDto.DebitEntries.builder()
                    .debitAccountNumber(loan.getRepaymentAcct())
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
