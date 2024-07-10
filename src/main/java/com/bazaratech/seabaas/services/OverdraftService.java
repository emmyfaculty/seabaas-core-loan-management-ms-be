package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import com.bazaratech.seabaas.services.LoanDisbursementService;


import com.bazaratech.seabaas.client.account.management.AccountUpdateRequestDto;
import com.bazaratech.seabaas.client.account.management.AccountUpdateResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.OverdraftTransactionDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.dto.response.RecordDashboardSummaryDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.OverdraftTransactionTypeEnum;
import com.bazaratech.seabaas.enums.ProductTypeEnum;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;
import com.bazaratech.seabaas.model.OverdraftTransactionModel;
import com.bazaratech.seabaas.repository.OverdraftContactRepository;
import com.bazaratech.seabaas.repository.OverdraftSessionRepository;
import com.bazaratech.seabaas.repository.OverdraftTransactionRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.validation.Valid;

@Service
public class OverdraftService {
    private final static Logger log = LoggerFactory.getLogger(OverdraftService.class);
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final OverdraftContactRepository overdraftContactRepository;
    private final OverdraftSessionRepository overdraftSessionRepository;
    private final OverdraftTransactionRepository overdraftTransactionRepository;
    private final AccountManagementClient accountManagementClient;
    private final LoanDisbursementService loanDisbursementService;
    private final AccountRetrieverClient accountRetrieverClient;
    private final ObjectMapper objectMapper;
    private final String branchCode = "HQ";
    private final String SYSTEM_NAME = "loan management service";

    @Autowired
    public OverdraftService(RetrieveProductCreditFactoryDetails productDetails, ObjectMapper objectMapper,
                            LoanDisbursementService loanDisbursementService, OverdraftContactRepository overdraftContactRepository,
                            AccountManagementClient accountManagementClient,
                            OverdraftTransactionRepository overdraftTransactionRepository,
                            OverdraftSessionRepository overdraftSessionRepository, AccountRetrieverClient accountRetrieverClient) {
        this.productDetails = productDetails;
        this.overdraftContactRepository = overdraftContactRepository;
        this.accountManagementClient = accountManagementClient;
        this.overdraftTransactionRepository = overdraftTransactionRepository;
        this.overdraftSessionRepository = overdraftSessionRepository;
        this.accountRetrieverClient = accountRetrieverClient;
        this.objectMapper = objectMapper;
        this.loanDisbursementService = loanDisbursementService;
    }

    public OverdraftContractModel CreateOverdraftContract(OverdraftContractDto overdraftContractDto,
                                                          UserProfileDto userProfileDto, String token) {

        ProductResponseDto productResponseDto;
        OverdraftContractModel overdraftContractModel = new OverdraftContractModel();
        UUID accountUUID = null;

        Double overdraftLimit = overdraftContractDto.getOverdraftLimit();


        try {
            productResponseDto = productDetails.retrieveProductDetails(overdraftContractDto.getProductId());

            
            if (overdraftContractDto.getOverdraftLimit() == null || overdraftContractDto.getOverdraftLimit() == 0.0) {
                overdraftLimit = productResponseDto.getResponseData().getMaxLoanPrincipal();
            }

            if (overdraftContractDto.getInterestRate() == 0.0) {
                overdraftContractDto.setInterestRate(productResponseDto.getResponseData().getMaxInterestRate());
            }

            log.info("Overdraft Product Response: {}", objectMapper.writeValueAsString(productResponseDto));
        } catch (Exception e) {
            log.info("Overdraft Create | Exception: ", e);
            throw new NotFoundException(" Error retreving loan product : " + e.getLocalizedMessage());
        }

        try {
            // get account details
            ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                    .fetchAccountDetails(overdraftContractDto.getAccountNumber(),
                            CommonUtil.prependBearerToAccessToken(token));

            log.info("Overdraft Create | Account Details: {}", objectMapper.writeValueAsString(accountdetails));

            if (accountdetails.getBody().getValue() == null) {
                throw new NotFoundException("Account not found");
            }

            accountUUID = accountdetails.getBody().getValue().getAccountUUID();

            // check if overdraft contract already exists
            overdraftContactRepository.findByAccountUUIDAndStatus(accountUUID, "ACTIVE")
                    .ifPresent(overdraftResponse -> {
                        throw new InternalErrorException("Overdraft contract already exists for account");
                    });

            overdraftContractModel.setAccountNumber(overdraftContractDto.getAccountNumber());
            overdraftContractModel.setAccountName(accountdetails.getBody().getValue().getAccountName());
            overdraftContractModel.setAccountUUID(accountUUID);
            overdraftContractModel.setCustomerId(overdraftContractDto.getCustomerId());
            overdraftContractModel.setProductId(overdraftContractDto.getProductId());
            overdraftContractModel.setProductName(productResponseDto.getResponseData().getName());
            overdraftContractModel.setMaxPrincipalLimit(overdraftLimit);
            overdraftContractModel.setMinPrincipalLimit(productResponseDto.getResponseData().getMinLoanPrincipal());
            overdraftContractModel.setTotalPrincipal(0.0);
            overdraftContractModel.setInterestRate(overdraftContractDto.getInterestRate());
            overdraftContractModel.setStatus("ACTIVE");
            overdraftContractModel.setCurrency(productResponseDto.getResponseData().getCurrency());
            overdraftContractModel.setDueDateDuration(overdraftContractDto.getTenorPeriod());
            overdraftContractModel.setDueDateDurationValue(overdraftContractDto.getTenor());
            overdraftContractModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
            overdraftContractModel.setDateUpdated(new Timestamp(System.currentTimeMillis()));
            overdraftContractModel.setInitiatedById(overdraftContractDto.getInitiatedById());
            overdraftContractModel.setInitiatedByName(overdraftContractDto.getInitiatedByName());
            overdraftContractModel.setApprovedById(overdraftContractDto.getApprovedById());
            overdraftContractModel.setApprovedByName(overdraftContractDto.getApprovedByName());
            overdraftContractModel.setExpiryDate(overdraftContractDto.getExpiryDate());

            log.info("Overdraft Product Response: {}", objectMapper.writeValueAsString(productResponseDto));

        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error retreving account details : " + e.getLocalizedMessage());
        }

        if (!productResponseDto.getResponseData().getProductTypeName().equals(ProductTypeEnum.Overdraft.toString())) {
            log.error("Overdraft Create | Exception: product not an overdraft product");
            throw new InternalErrorException("Overdraft Create | Exception: product not an overdraft product");
        }

        if (productResponseDto.getResponseData().getMaxLoanPrincipal() < overdraftContractDto.getOverdraftLimit()
                || productResponseDto.getResponseData().getMinLoanPrincipal() > overdraftContractDto
                .getOverdraftLimit()) {
            log.error("Overdraft Create | Exception: overdraft limit not within product limit range");
            throw new InternalErrorException(
                    "Overdraft Create | Exception: overdraft limit not within product limit range");
        }

        try {
            // post journal entry for overdraft mapping
            postJournalMapping(overdraftContractModel);
        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(
                    " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
        }

        try {

            // Update Account, to include overdraft
            AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
            accountUpdateRequestDto.setAccountUuid(accountUUID.toString());
            accountUpdateRequestDto.setLedgerDescription("Overdraft Contract creation");
            accountUpdateRequestDto.setIsProductLedger(true);
            accountUpdateRequestDto.setIsSystemEntry(true);
            accountUpdateRequestDto.setPnd(false);
            accountUpdateRequestDto.setPnc(false);
            accountUpdateRequestDto.setAccountStatus("ACTIVE");
            accountUpdateRequestDto.setApprovedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname());
            accountUpdateRequestDto.setIsLocked(false);
            accountUpdateRequestDto.setAccountType("OVERDRAFT");
            accountUpdateRequestDto.setOverdraftLimit(overdraftLimit);
  
            // token = CommonUtil.prependBearerToAccessToken(token);
            log.info("Overdraft Create | Account Update Request: {}",
                    objectMapper.writeValueAsString(accountUpdateRequestDto));
            ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
                    .updateAccount(accountUpdateRequestDto, token);

            log.info("Overdraft Create | Account Update Response: {}", response);

            if (response.getStatusCode().is2xxSuccessful()) { // Create overdraft contract if account update is
                // successful
                return overdraftContactRepository.save(overdraftContractModel);
            } else {
                // reverse journal transaction
                throw new InternalErrorException(
                        "An error occurred while updating account. Kindly contact systems administrato");
            }

        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error updating account : " + e.getLocalizedMessage());
        }
    }


    public void UpdateOverdraftContract(@Valid OverdraftContractDto overdraftContractDto, UUID overdraftId) {

        Optional<OverdraftContractModel> overdraftContractModel = overdraftContactRepository.findById(overdraftId);

        if(overdraftContractModel.isPresent()){
            OverdraftContractModel overdraftContract = overdraftContractModel.get();

            overdraftContract.setInterestRate(overdraftContractDto.getInterestRate());
            overdraftContract.setDueDateDuration(overdraftContractDto.getTenorPeriod());
            overdraftContract.setDueDateDurationValue(overdraftContractDto.getTenor());
            overdraftContract.setDateUpdated(new Timestamp(System.currentTimeMillis()));
            overdraftContract.setInitiatedById(overdraftContractDto.getInitiatedById());
            overdraftContract.setInitiatedByName(overdraftContractDto.getInitiatedByName());
            overdraftContract.setApprovedById(overdraftContractDto.getApprovedById());
            overdraftContract.setApprovedByName(overdraftContractDto.getApprovedByName());

            overdraftContactRepository.save(overdraftContract);
        } else {
            throw new InternalErrorException("Overdraft contract not found");
        } 

    }


    public void CancelOverdraftContract(UUID AccountUUID, String token, UserProfileDto userProfileDto) {
        OverdraftContractModel overdraftContractModel = overdraftContactRepository.findByAccountUUIDAndStatus(AccountUUID, "ACTIVE")
                .orElse(null);

        if (overdraftContractModel == null) {
            throw new InternalErrorException("Overdraft contract not found");
        }

        if (overdraftContractModel.getTotalPrincipal() > 0.0) {
            throw new InternalErrorException("Overdraft contract has outstanding balance");
        }

        overdraftContractModel.setStatus("INACTIVE");

        // Update Account number, to include overdraft
        AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
        accountUpdateRequestDto.setAccountUuid(AccountUUID.toString());
        accountUpdateRequestDto.setLedgerDescription("Overdraft Contract creation");
        accountUpdateRequestDto.setIsProductLedger(true);
        accountUpdateRequestDto.setIsSystemEntry(true);
        accountUpdateRequestDto.setPnd(false);
        accountUpdateRequestDto.setPnc(false);
        accountUpdateRequestDto.setAccountStatus("ACTIVE");
        accountUpdateRequestDto.setApprovedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname());
        accountUpdateRequestDto.setIsLocked(false);
        accountUpdateRequestDto.setAccountType("OVERDRAFT");
        accountUpdateRequestDto.setOverdraftLimit(0.0);

        try {
            token = CommonUtil.prependBearerToAccessToken(token);
            ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
                    .updateAccount(accountUpdateRequestDto, token);

            if (response.getStatusCode().is2xxSuccessful()) { // cancel overdraft contract if account update is
                // successful
                overdraftContactRepository.save(overdraftContractModel);
            } else {
                throw new InternalErrorException(
                        "An error occurred while updating account. Kindly contact systems administrato");
            }

        } catch (Exception e) {
            log.error("Overdraft Cancel | Exception: ", e);
            throw new InternalErrorException(" Error cancelling overdraft contract : " + e.getLocalizedMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public Page<OverdraftContractModel> getOverdraftContracts(Pageable pageable, String approvedBy, String initiatedBy, UserProfileDto userProfileDto) {
        boolean isApprovedByMe = approvedBy.equals("ME");
        boolean isInitiatedByMe = initiatedBy.equals("ME");
    
        if(isApprovedByMe){
            return (Page<OverdraftContractModel>) overdraftContactRepository.findAllByApprovedById(userProfileDto.getId(), pageable);
        } else if(isInitiatedByMe) {
            return (Page<OverdraftContractModel>) overdraftContactRepository.findAllByInitiatedById(userProfileDto.getId(), pageable);
        } else {
            return (Page<OverdraftContractModel>) overdraftContactRepository.findAll(pageable);
        }
    }

    public OverdraftContractModel getOverdraftContract(UUID accountUUID, String status) {
        return overdraftContactRepository.findByAccountUUIDAndStatus(accountUUID,status).orElse(null);
    }

    public List<OverdraftTransactionModel> getOverdraftTransactions(UUID OverdraftSessionId) {
        return overdraftTransactionRepository.findByOverdraftSessionId(OverdraftSessionId);
    }

    public List<OverdraftContractModel> getOverdraftTransactionsPerCustomer(UUID CustomerID, Pageable pageable) {
        return overdraftContactRepository.findAllByCustomerId(CustomerID, pageable);
    }

    public List<OverdraftSessionModel> getOverdraftSessionPreOverdraft(UUID OverdraftId) {
        return overdraftSessionRepository.findAllByOverdraftId(OverdraftId);
    }

    
    public RecordDashboardSummaryDto getOverdraftDashboard(UserProfileDto userProfile) {
        RecordDashboardSummaryDto recordDashboardSummaryDto = new RecordDashboardSummaryDto();
        recordDashboardSummaryDto.setAll(overdraftContactRepository.count());
        recordDashboardSummaryDto.setApproved(overdraftContactRepository.count());
        recordDashboardSummaryDto.setPerforming(overdraftContactRepository.countByStatus("ACTIVE"));
        recordDashboardSummaryDto.setNonPerforming(0);
        recordDashboardSummaryDto.setClosed(overdraftContactRepository.countByStatus("INACTIVE"));
        return recordDashboardSummaryDto;
    }

    public OverdraftSessionModel registerOverdraftTransaction(OverdraftTransactionDto newOverdraftTransaction) {

        Optional<OverdraftContractModel> overdraftContractPromise = overdraftContactRepository
                .findByAccountNumberAndStatus(newOverdraftTransaction.getAccountNumber(), "ACTIVE");

        if (overdraftContractPromise.isPresent()) {

            OverdraftContractModel overdraftContract = overdraftContractPromise.get();

            log.info("Overdraft Session: {}", newOverdraftTransaction);

            if (newOverdraftTransaction.getTransactionType().toString().equals("Withdrawal")) {

                Optional<OverdraftSessionModel> overdraftSessionPromise = overdraftSessionRepository
                        .findByOverdraftIdAndStatus(overdraftContract.getId(), "ACTIVE");

                if (overdraftSessionPromise.isPresent()) {
                    OverdraftSessionModel currentOverdraftSession = overdraftSessionPromise.get();

                    log.info("Overdraft Session getMaxPrincipalimit: {}", overdraftContract.getMaxPrincipalLimit());
                    log.info("Overdraft Session getPrincipal: {}", currentOverdraftSession.getPrincipal());

                    if (overdraftContract.getMaxPrincipalLimit() < (currentOverdraftSession.getPrincipal()
                            + currentOverdraftSession.getAccruedInterest() + currentOverdraftSession.getPenalty()
                            + currentOverdraftSession.getTaxesAndCharges() + newOverdraftTransaction.getAmount())) {
                        throw new InternalErrorException("Customer overdraft limit exceeded");
                    }

                    overdraftContract.setTotalPrincipal(
                            overdraftContract.getTotalPrincipal() + newOverdraftTransaction.getAmount());

                    currentOverdraftSession
                            .setPrincipal(currentOverdraftSession.getPrincipal() + newOverdraftTransaction.getAmount());
                    currentOverdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
                    BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(overdraftContract.getDueDateDurationValue(),
                            overdraftContract.getDueDateDuration());
                            currentOverdraftSession.setDueDate(LocalDateTime.now().plusDays(dayDiff.longValue()));

                    OverdraftTransactionModel overdraftTransactionModel = new OverdraftTransactionModel();
                    overdraftTransactionModel.setOverdraftSessionId(currentOverdraftSession.getId());
                    overdraftTransactionModel.setValue(newOverdraftTransaction.getAmount());
                    overdraftTransactionModel.setTransactionType(newOverdraftTransaction.getTransactionType());
                    overdraftTransactionModel.setTransactionId(newOverdraftTransaction.getTransactionId());
                    overdraftTransactionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));

                    try {
                        // post journal entry for overdraft mapping
                        postJournalWithdrawal(overdraftContract, newOverdraftTransaction.getAmount());
                    } catch (Exception e) {
                        log.error("Overdraft Create | Exception: ", e);
                        throw new InternalErrorException(
                                " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                    }

                    overdraftContactRepository.save(overdraftContract);
                    overdraftTransactionRepository.save(overdraftTransactionModel);
                    return overdraftSessionRepository.save(currentOverdraftSession);

                } else {

                    if (overdraftContract.getMaxPrincipalLimit() < (overdraftContract.getTotalPrincipal()
                            + newOverdraftTransaction.getAmount())) {
                        throw new InternalErrorException("Customer overdraft limit exceeded");
                    }

                    OverdraftSessionModel overdraftSessionModel = new OverdraftSessionModel();
                    overdraftSessionModel.setOverdraftId(overdraftContract.getId());
                    overdraftSessionModel.setPrincipal(newOverdraftTransaction.getAmount());
                    overdraftSessionModel.setAccruedInterest(0.0);
                    overdraftSessionModel.setTaxesAndCharges(0.0);
                    overdraftSessionModel.setInterestPaid(0.0);
                    overdraftSessionModel.setPrincipalPaid(0.0);
                    overdraftSessionModel.setTaxesAndChargesPaid(0.0);
                    overdraftSessionModel.setPenalty(0.0);
                    overdraftSessionModel.setPenaltyPaid(0.0);
                    overdraftSessionModel.setStatus("ACTIVE");
                    overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
                    BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(overdraftContract.getDueDateDurationValue(),
                            overdraftContract.getDueDateDuration());
                            overdraftSessionModel.setDueDate(LocalDateTime.now().plusDays(dayDiff.longValue()));                 

                    try {
                        // post journal entry for overdraft mapping
                        postJournalWithdrawal(overdraftContract, newOverdraftTransaction.getAmount());
                    } catch (Exception e) {
                        log.error("Overdraft Create | Exception: ", e);
                        throw new InternalErrorException(
                                " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                    }

                    OverdraftSessionModel savedOverdraftSessionModel = overdraftSessionRepository
                            .save(overdraftSessionModel);

                    OverdraftTransactionModel overdraftTransactionModel = new OverdraftTransactionModel();
                    overdraftTransactionModel.setOverdraftSessionId(savedOverdraftSessionModel.getId());
                    overdraftTransactionModel.setValue(newOverdraftTransaction.getAmount());
                    overdraftTransactionModel.setTransactionType(newOverdraftTransaction.getTransactionType());
                    overdraftTransactionModel.setTransactionId(newOverdraftTransaction.getTransactionId());
                    overdraftTransactionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
                    overdraftTransactionRepository.save(overdraftTransactionModel);

                    overdraftContract.setTotalPrincipal(
                        overdraftContract.getTotalPrincipal() + newOverdraftTransaction.getAmount());
                    overdraftContactRepository.save(overdraftContract);
                    return savedOverdraftSessionModel;
                }

            } else if (newOverdraftTransaction.getTransactionType().toString().equals("Repayment")) {

                Optional<OverdraftSessionModel> overdraftSessionPromise = overdraftSessionRepository
                        .findByOverdraftIdAndStatus(overdraftContract.getId(), "ACTIVE");

                if (!overdraftSessionPromise.isPresent()) {
                    throw new InternalErrorException("No Overdraft session found for repayment");
                }

                OverdraftSessionModel overdraftSession = overdraftSessionPromise.get();

                Double outstandingPaidAmount = newOverdraftTransaction.getAmount();
                OverdraftTransactionModel overdraftTransactionModel = new OverdraftTransactionModel();

                // collect penalties
                if (overdraftSession.getPenalty() > 0.00) {
                    if (overdraftSession.getPenalty() >= outstandingPaidAmount && outstandingPaidAmount > 0.0) {

                        try {
                            postJournalPenaltyRepayment(overdraftContract, outstandingPaidAmount);
                        } catch (Exception e) {
                            log.error("Overdraft Session | Exception: ", e);
                            throw new InternalErrorException(
                                    " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                        }

                        overdraftSession.setPenalty(overdraftSession.getPenalty() - outstandingPaidAmount);
                        overdraftSession.setPenaltyPaid(outstandingPaidAmount);

                        overdraftTransactionModel.setValue(outstandingPaidAmount);
                        overdraftTransactionModel.setTransactionType(OverdraftTransactionTypeEnum.PenaltyRepayment);

                        
                        outstandingPaidAmount = 0.0;

                    } else {
                        try {
                            postJournalPenaltyRepayment(overdraftContract, overdraftSession.getPenalty());
                        } catch (Exception e) {
                            log.error("Overdraft Session | Exception: ", e);
                            throw new InternalErrorException(
                                    " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                        }

                        overdraftSession.setPenaltyPaid(overdraftSession.getPenalty());
                        overdraftSession.setPenalty(0.0);

                        overdraftTransactionModel.setValue(overdraftSession.getPenalty());
                        overdraftTransactionModel.setTransactionType(OverdraftTransactionTypeEnum.PenaltyRepayment);

                        outstandingPaidAmount = outstandingPaidAmount - overdraftSession.getPenalty();
                    }
                }

                // collect interest
                if (overdraftSession.getAccruedInterest() > 0.00 && outstandingPaidAmount > 0.0) {
                    if (overdraftSession.getAccruedInterest() >= outstandingPaidAmount) {

                        try {
                            // post journal entry for overdraft mapping
                            postJournalInterestRepayment(overdraftContract, outstandingPaidAmount);
                        } catch (Exception e) {
                            log.error("Overdraft Session | Exception: ", e);
                            throw new InternalErrorException(
                                    " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                        }

                        outstandingPaidAmount = 0.0;

                        overdraftSession
                        .setAccruedInterest(overdraftSession.getAccruedInterest() - outstandingPaidAmount);
                overdraftSession.setInterestPaid(overdraftSession.getInterestPaid() + outstandingPaidAmount);

                        overdraftTransactionModel.setValue(outstandingPaidAmount);
                        overdraftTransactionModel.setTransactionType(OverdraftTransactionTypeEnum.InterestPayment);


                    } else {

                        try {
                            // post journal entry for overdraft mapping
                            postJournalInterestRepayment(overdraftContract, overdraftSession.getAccruedInterest());
                        } catch (Exception e) {
                            log.error("Overdraft Session | Exception: ", e);
                            throw new InternalErrorException(
                                    " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                        }

                        outstandingPaidAmount = outstandingPaidAmount - overdraftSession.getAccruedInterest();
                        overdraftTransactionModel.setValue(overdraftSession.getAccruedInterest());
                        overdraftSession.setInterestPaid(
                                overdraftSession.getInterestPaid() + overdraftSession.getAccruedInterest());
                        overdraftSession.setAccruedInterest(0.0);
                    }
                }

                // collect principal
                if (overdraftSession.getPrincipal() > 0.00 && outstandingPaidAmount > 0.0) {
                    if (overdraftSession.getPrincipal() >= outstandingPaidAmount) {

                        try {
                            // post journal entry for overdraft mapping
                            postJournalPrincipalRepayment(overdraftContract, outstandingPaidAmount);
                        } catch (Exception e) {
                            log.error("Overdraft Session | Exception: ", e);
                            throw new InternalErrorException(
                                    " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                        }

                        overdraftSession.setPrincipal(overdraftSession.getPrincipal() - outstandingPaidAmount);
                        overdraftTransactionModel.setValue(outstandingPaidAmount);
                        overdraftTransactionModel.setTransactionType(OverdraftTransactionTypeEnum.PrincipalRepayment);
                        outstandingPaidAmount = 0.0;
                    } else {
                        try {
                            // post journal entry for overdraft mapping
                            postJournalPrincipalRepayment(overdraftContract, overdraftSession.getPrincipal());
                        } catch (Exception e) {
                            log.error("Overdraft Session | Exception: ", e);
                            throw new InternalErrorException(
                                    " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                        }

                        overdraftTransactionModel.setValue(overdraftSession.getPrincipal());
                        overdraftTransactionModel.setTransactionType(OverdraftTransactionTypeEnum.PrincipalRepayment);
                        outstandingPaidAmount = outstandingPaidAmount - overdraftSession.getPrincipal();
                        overdraftSession.setPrincipal(0.0);
                    }
                }

                overdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
            
                overdraftTransactionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
                overdraftTransactionModel.setOverdraftSessionId(overdraftSession.getId());
                overdraftTransactionModel.setTransactionType(newOverdraftTransaction.getTransactionType());
                overdraftTransactionModel.setTransactionId(newOverdraftTransaction.getTransactionId());

                overdraftTransactionRepository.save(overdraftTransactionModel);
                return overdraftSessionRepository.save(overdraftSession);

            } else {
                throw new InternalErrorException("Invalid transaction type");
            }

        } else {
            throw new InternalErrorException("Active Overdraft contract not found");
        }

    }

    public List<OverdraftSessionModel> getAllOverdraftSession(UUID accountUUID) {
        return overdraftSessionRepository.findAllByOverdraftId(accountUUID);
    }

    public Optional<OverdraftSessionModel> getActiveOverdraftSession(UUID accountUUID) {
        return overdraftSessionRepository.findByOverdraftIdAndStatus(accountUUID, "ACTIVE");
    }

    public void OverDraftEODActivites(String token, UserProfileDto userProfileDt) {

        List<OverdraftContractModel> activeOverdraftContracts = overdraftContactRepository.findAllByStatus("ACTIVE");
        
        // check for expired overdraft contracts and set to inactive
        for (OverdraftContractModel overdraftContract : activeOverdraftContracts) {
           if(overdraftContract.getExpiryDate() != null && overdraftContract.getExpiryDate().isBefore(LocalDateTime.now())){
               overdraftContract.setStatus("INACTIVE");
               overdraftContactRepository.save(overdraftContract);

                log.info("Overdraft Session | Overdraft contract has expired");
           } 
        }

        List<OverdraftSessionModel> activeOverdraftSessions = overdraftSessionRepository.findAllByStatus("ACTIVE");
        for (OverdraftSessionModel overdraftSession : activeOverdraftSessions) {

            Optional<OverdraftContractModel> overdraftContractPromise = overdraftContactRepository
                    .findById(overdraftSession.getOverdraftId());

            if (overdraftContractPromise.isPresent()) {
                OverdraftContractModel overdraftContract = overdraftContractPromise.get();

                // check if overdraft contract is inactive and has no outstanding balance then make overdraft session inactive
                if(overdraftContract.getStatus().equals("INACTIVE") && overdraftContract.getTotalPrincipal() == 0.0){
                    overdraftSession.setStatus("INACTIVE");
                    overdraftSessionRepository.save(overdraftSession);

                    log.info("Overdraft Session | Overdraft contract is inactive and has no outstanding balance");

                    return;
                }

                Double overDraftInterest = ((overdraftContract.getInterestRate() / 100) / 365)
                        * overdraftSession.getPrincipal();
                overdraftSession.setAccruedInterest(overdraftSession.getAccruedInterest() + overDraftInterest);

                try {
                    // post journal entry for overdraft mapping
                    if(overDraftInterest > 0.0){
                        postJournalInterestAccural(overdraftContract, overDraftInterest);
                    }                  
                } catch (Exception e) {
                    log.error("Overdraft Session | Exception: ", e);
                    throw new InternalErrorException(
                            " Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                }

                overdraftSessionRepository.save(overdraftSession);

            } else {
                throw new InternalErrorException("Overdraft contract not found");
            }
        }

    }

    private void postJournalMapping(OverdraftContractModel overdraft) throws Exception {

        List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.OverdraftMapping);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Debit")) {
                    DebitEntries debitEntry = DebitEntries.builder()
                            .debitAccountNumber(ledger.getAccountNumber())
                            .debitNarration("Overdraft mapping | Account number [" + overdraft.getAccountNumber() + "]")
                            .debitAmount(overdraft.getMaxPrincipalLimit())
                            .build();

                    debitEntries.add(debitEntry);
                } else {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(
                                    "Overdraft mapping | Account number [" + overdraft.getAccountNumber() + "]")
                            .creditAmount(overdraft.getMaxPrincipalLimit())
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId(overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(branchCode)
                    .approvedByBranchCode(branchCode)
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(creditEntries)
                    .debitEntries(debitEntries)
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft mapping journal posted | ", response);

        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft mapping journal  | " + overdraft.getMaxPrincipalLimit() + " ", e);
            throw e;
        }
    }

    private void postJournalWithdrawal(OverdraftContractModel overdraft, Double amount) throws Exception {

        List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.OverdraftUsage);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {

                if (ledger.getType().equalsIgnoreCase("Debit")) {
                    DebitEntries debitEntry = DebitEntries.builder()
                            .debitAccountNumber(ledger.getAccountNumber())
                            .debitNarration(
                                    "Overdraft withdrawal | Account number [" + overdraft.getAccountNumber() + "]")
                            .debitAmount(amount)
                            .build();

                    debitEntries.add(debitEntry);
                } else {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(
                                    "Overdraft withdrawal | Account number [" + overdraft.getAccountNumber() + "]")
                            .creditAmount(amount)
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId(overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(branchCode)
                    .approvedByBranchCode(branchCode)
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(creditEntries)
                    .debitEntries(debitEntries)
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft withdrawal journal posted | ", response);
        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft withdrawal journal  | " + amount + " ", e);
            throw e;
        }
    }

    private void postJournalPrincipalRepayment(OverdraftContractModel overdraft, Double amount) throws Exception {

        List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PrincipalRepayment);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {

                if (ledger.getType().equalsIgnoreCase("Debit")) {
                    DebitEntries debitEntry = DebitEntries.builder()
                            .debitAccountNumber(ledger.getAccountNumber())
                            .debitNarration("Overdraft Principal Repayment | Account number ["
                                    + overdraft.getAccountNumber() + "]")
                            .debitAmount(amount)
                            .build();

                    debitEntries.add(debitEntry);
                } else {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration("Overdraft Principal Repayment | Account number ["
                                    + overdraft.getAccountNumber() + "]")
                            .creditAmount(amount)
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId(overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(branchCode)
                    .approvedByBranchCode(branchCode)
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(creditEntries)
                    .debitEntries(debitEntries)
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Principal Repayment | Overdraft withdrawal journal posted | ", response);

        } catch (Exception e) {
            log.error("Overdraft Principal Repayment | Overdraft withdrawal journal  | " + amount + " ", e);
            throw e;
        }
    }

    private void postJournalInterestRepayment(OverdraftContractModel overdraft, Double amount) throws Exception {

        List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Debit")) {
                    DebitEntries debitEntry = DebitEntries.builder()
                            .debitAccountNumber(ledger.getAccountNumber())
                            .debitNarration("Overdraft Interest Repayment | Account number ["
                                    + overdraft.getAccountNumber() + "]")
                            .debitAmount(amount)
                            .build();

                    debitEntries.add(debitEntry);
                } else {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration("Overdraft Interest Repayment | Account number ["
                                    + overdraft.getAccountNumber() + "]")
                            .creditAmount(amount)
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId(overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(branchCode)
                    .approvedByBranchCode(branchCode)
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(creditEntries)
                    .debitEntries(debitEntries)
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft Interest Repayment journal posted | ", response);

        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft Interest Repayment journal  | " + amount + " ", e);
            throw e;
        }
    }

    private void postJournalPenaltyRepayment(OverdraftContractModel overdraft, Double amount) throws Exception {

        List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PenaltyRepayment);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Debit")) {
                    DebitEntries debitEntry = DebitEntries.builder()
                            .debitAccountNumber(ledger.getAccountNumber())
                            .debitNarration("Overdraft Penalty Repayment | Account number ["
                                    + overdraft.getAccountNumber() + "]")
                            .debitAmount(amount)
                            .build();

                    debitEntries.add(debitEntry);

                } else {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration("Overdraft Penalty Repayment | Account number ["
                                    + overdraft.getAccountNumber() + "]")
                            .creditAmount(amount)
                            .build();

                    creditEntries.add(creditEntry);
                }
            });

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId(overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(branchCode)
                    .approvedByBranchCode(branchCode)
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(creditEntries)
                    .debitEntries(debitEntries)
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft Penalty Repayment journal posted | ", response);

        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft Penalty Repayment journal  | " + amount + " ", e);
            throw e;
        }
    }

    private void postJournalInterestAccural(OverdraftContractModel overdraft, Double amount) throws Exception {

        List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
        List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestAccrual);

            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                if (ledger.getType().equalsIgnoreCase("Debit")) {
                    DebitEntries debitEntry = DebitEntries.builder()
                            .debitAccountNumber(ledger.getAccountNumber())
                            .debitNarration(
                                    "Overdraft Interest Accural | Account number [" + overdraft.getAccountNumber()
                                            + "]")
                            .debitAmount(amount)
                            .build();

                    debitEntries.add(debitEntry);
                } else {
                    CreditEntries creditEntry = CreditEntries.builder()
                            .creditAccountNumber(ledger.getAccountNumber())
                            .creditNarration(
                                    "Overdraft Interest Accural | Account number [" + overdraft.getAccountNumber()
                                            + "]")
                            .creditAmount(amount)
                            .build();

                    creditEntries.add(creditEntry);
                }

            });

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId(overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(branchCode)
                    .approvedByBranchCode(branchCode)
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(creditEntries)
                    .debitEntries(debitEntries)
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Interest Accural | Overdraft Interest journal posted | ", response);

        } catch (Exception e) {
            log.error("Overdraft Interest Accural | Overdraft Interest journal  | " + amount + " ", e);
            throw e;
        }
    }

}
