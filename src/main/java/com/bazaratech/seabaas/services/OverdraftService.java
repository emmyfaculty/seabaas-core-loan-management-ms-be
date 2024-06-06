package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.client.account.management.AccountUpdateRequestDto;
import com.bazaratech.seabaas.client.account.management.AccountUpdateResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.OverdraftSessionDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.ProductTypeEnum;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;
import com.bazaratech.seabaas.model.OverdraftTransactionModel;
import com.bazaratech.seabaas.repository.OverdraftContactRepository;
import com.bazaratech.seabaas.repository.OverdraftSessionRepository;
import com.bazaratech.seabaas.repository.OverdraftTransactionRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import static com.bazaratech.seabaas.util.CommonUtil.extractBranchCode;


@Service
public class OverdraftService {
    private final static Logger log = LoggerFactory.getLogger(OverdraftService.class);
    private final RetrieveProductDetails productDetails;
    private final OverdraftContactRepository overdraftContactRepository;
    private final OverdraftSessionRepository overdraftSessionRepository;
    private final OverdraftTransactionRepository overdraftTransactionRepository;
    private final AccountManagementClient accountManagementClient;
    private final LoanDisbursementService loanDisbursementService;
    private final AccountRetrieverClient accountRetrieverClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public OverdraftService(RetrieveProductDetails productDetails, ObjectMapper objectMapper, LoanDisbursementService loanDisbursementService,  OverdraftContactRepository overdraftContactRepository, AccountManagementClient accountManagementClient, OverdraftTransactionRepository overdraftTransactionRepository, OverdraftSessionRepository overdraftSessionRepository, AccountRetrieverClient accountRetrieverClient) {
        this.productDetails = productDetails;
        this.overdraftContactRepository = overdraftContactRepository;
        this.accountManagementClient = accountManagementClient;
        this.overdraftTransactionRepository = overdraftTransactionRepository;
        this.overdraftSessionRepository = overdraftSessionRepository;
        this.accountRetrieverClient = accountRetrieverClient;
        this.objectMapper = objectMapper;
        this.loanDisbursementService = loanDisbursementService;
    }

    

    public OverdraftContractModel CreateOverdraftContract(OverdraftContractDto overdraftContractDto, UserProfileDto userProfileDto, String token) {

        ProductResponseDto productResponseDto;
        OverdraftContractModel overdraftContractModel = new OverdraftContractModel();
        UUID accountUUID = null;

        try {
            productResponseDto = productDetails.retrieveProductDetails(overdraftContractDto.getProductId(), token);
        } catch (Exception e) {
            log.info("Overdraft Create | Exception: ", e);
            throw new NotFoundException(" Error retreving loan product : " + e.getLocalizedMessage());
        }

        try {
            // get account details
            ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                    .fetchAccountDetails(overdraftContractDto.getAccountNumber(), CommonUtil.prependBearerToAccessToken(token));

                    if (accountdetails.getBody().getValue() == null) {
                        throw new NotFoundException("Account not found");
                    }

                    accountUUID = accountdetails.getBody().getValue().getAccountUUID();

                    // check if overdraft contract already exists
                    overdraftContactRepository.findByAccountUUIDAndStatus(accountUUID, "ACTIVE").ifPresent(overdraftResponse -> {
                        throw new InternalErrorException("Overdraft contract already exists for account");
                    });

                   
                    overdraftContractModel.setAccountNumber(overdraftContractDto.getAccountNumber());
                    overdraftContractModel.setAccountName(accountdetails.getBody().getValue().getAccountName());
                    overdraftContractModel.setAccountUUID(accountUUID);
                    overdraftContractModel.setCustomerId(overdraftContractDto.getCustomerId());
                    overdraftContractModel.setProductId(overdraftContractDto.getProductId());
                    overdraftContractModel.setProductName(productResponseDto.getResponseData().getName());
                    overdraftContractModel.setMaxPrincipalLimit(productResponseDto.getResponseData().getMaxLoanPrincipal());
                    overdraftContractModel.setMinPrincipalLimit(productResponseDto.getResponseData().getMinLoanPrincipal());
                    overdraftContractModel.setTotalPrincipal(overdraftContractDto.getOverdraftLimit());
                    overdraftContractModel.setInterestRate(overdraftContractDto.getInterestRate());
                    overdraftContractModel.setTotalAccruedInterest(0.0);
                    overdraftContractModel.setTotalTaxesAndCharges(0.0);
                    overdraftContractModel.setStatus("ACTIVE");
                    overdraftContractModel.setCurrency(productResponseDto.getResponseData().getCurrency());
                    overdraftContractModel.setDueDateDuration(overdraftContractDto.getTenorPeriod());
                    overdraftContractModel.setDueDateDurationValue(overdraftContractDto.getTenor());
                    overdraftContractModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
                    overdraftContractModel.setDateUpdated(new Timestamp(System.currentTimeMillis()));


                    log.info("Overdraft Product Response: {}", objectMapper.writeValueAsString(productResponseDto));


        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error retreving account details : " + e.getLocalizedMessage());
        }
       
   
        if(!productResponseDto.getResponseData().getProductTypeName().equals(ProductTypeEnum.Overdraft.toString())){
            log.error("Overdraft Create | Exception: product not an overdraft product");
            throw new InternalErrorException("Overdraft Create | Exception: product not an overdraft product");
        }

        if (productResponseDto.getResponseData().getMaxLoanPrincipal() < overdraftContractDto.getOverdraftLimit() || productResponseDto.getResponseData().getMinLoanPrincipal() > overdraftContractDto.getOverdraftLimit()){
            log.error("Overdraft Create | Exception: overdraft limit not within product limit range");
            throw new InternalErrorException("Overdraft Create | Exception: overdraft limit not within product limit range");
        }

       

        try {
            // post journal entry for overdraft mapping
            postJournalMapping(overdraftContractModel, token, userProfileDto);
        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error posting journal for overdraft contract : " + e.getLocalizedMessage());
        }



        try {

            //Update Account, to include overdraft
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
            accountUpdateRequestDto.setOverdraftLimit(overdraftContractDto.getOverdraftLimit());

            //token = CommonUtil.prependBearerToAccessToken(token);
            log.info("Overdraft Create | Account Update Request: {}", objectMapper.writeValueAsString(accountUpdateRequestDto));
            ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient.updateAccount(accountUpdateRequestDto, token);

            log.info("Overdraft Create | Account Update Response: {}", response);

            if (response.getStatusCode().is2xxSuccessful()) { // Create overdraft contract if account update is successful
                return overdraftContactRepository.save(overdraftContractModel);
            } else {
                // reverse journal transaction
                throw new InternalErrorException("An error occurred while updating account. Kindly contact systems administrato");
            }
            
        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error updating account : " + e.getLocalizedMessage());
        }
    }

    public void CancelOverdraftContract(UUID AccountUUID, String token, UserProfileDto userProfileDto) {
        OverdraftContractModel overdraftContractModel = overdraftContactRepository.findByAccountUUID(AccountUUID).orElse(null);

        if (overdraftContractModel == null) {
            throw new InternalErrorException("Overdraft contract not found");
        }

        overdraftContractModel.setStatus("INACTIVE");

        //Update Account number, to include overdraft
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
            ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient.updateAccount(accountUpdateRequestDto, token);

            if (response.getStatusCode().is2xxSuccessful()) { // cancel overdraft contract if account update is successful
                overdraftContactRepository.save(overdraftContractModel);
            } else {
                throw new InternalErrorException("An error occurred while updating account. Kindly contact systems administrato");
            }
            

        } catch (Exception e) {
            log.error("Overdraft Cancel | Exception: ", e);
            throw new InternalErrorException(" Error cancelling overdraft contract : " + e.getLocalizedMessage());
        }
    }

    public List<OverdraftContractModel> getOverdraftContracts() {
        return overdraftContactRepository.findAll();
    }

    public OverdraftContractModel getOverdraftContract(UUID AccountUUID) {
        return overdraftContactRepository.findByAccountUUID(AccountUUID).orElse(null);
    }

    public List<OverdraftTransactionModel> getOverdraftTransactions(UUID OverdraftId) {
        return overdraftTransactionRepository.findAllByOverdraftId(OverdraftId);
    }

    public List<OverdraftContractModel> getOverdraftTransactionsPerCustomer(UUID CustomerID) {
        return overdraftContactRepository.findAllByCustomerId(CustomerID);
    }

    public List<OverdraftSessionModel> getOverdraftSessionPreOverdraft(UUID OverdraftId) {
        return overdraftSessionRepository.findAllByOverdraftId(OverdraftId);
    }

    public OverdraftSessionModel createOverdraftSession(OverdraftSessionDto overdraftSession, String token, UserProfileDto userProfileDto) {

        Optional<OverdraftContractModel> overdraftContractPromise = overdraftContactRepository.findByAccountNumberAndStatus(overdraftSession.getAccountNumber(), "ACTIVE");

        if (overdraftContractPromise.isPresent()) {

            OverdraftContractModel overdraftContract = overdraftContractPromise.get();
            
            log.info("Overdraft Session: {}", overdraftSession);

            if (overdraftSession.getTransactionType().toString().equals("Withdrawal")) {
                if (overdraftContract.getMaxPrincipalLimit() < (overdraftContract.getTotalPrincipal() + overdraftSession.getAmount())) {
                    throw new InternalErrorException("Customer overdraft limit exceeded");
                } 

                overdraftContract.setTotalPrincipal(overdraftContract.getTotalPrincipal() + overdraftSession.getAmount());
                overdraftContactRepository.save(overdraftContract);

                OverdraftSessionModel overdraftSessionModel = new OverdraftSessionModel();
                overdraftSessionModel.setOverdraftId(overdraftContract.getId());
                overdraftSessionModel.setPrincipal(overdraftSession.getAmount());
                overdraftSessionModel.setAccruedInterest(0.0);
                overdraftSessionModel.setTaxesAndCharges(0.0);
                overdraftSessionModel.setStatus("ACTIVE");
                overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
                BigDecimal dayDiff =  CommonUtil.getTotalNumberOfDays(overdraftContract.getDueDateDurationValue(), overdraftContract.getDueDateDuration());
                overdraftSessionModel.setDueDate(new Timestamp(System.currentTimeMillis() + dayDiff.longValue() * 24 * 60 * 60 * 1000));
                
                OverdraftTransactionModel overdraftTransactionModel = new OverdraftTransactionModel();
                overdraftTransactionModel.setOverdraftId(overdraftContract.getId());
                overdraftTransactionModel.setValue(overdraftSession.getAmount().toString());
                overdraftTransactionModel.setTransactionType(overdraftSession.getTransactionType());
                overdraftTransactionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
                overdraftTransactionRepository.save(overdraftTransactionModel);

                // journal entrys

                try {
                    // post journal entry for overdraft mapping
                    postJournalWithdrawal(overdraftContract, token, userProfileDto);
                } catch (Exception e) {
                    log.error("Overdraft Create | Exception: ", e);
                    throw new InternalErrorException(" Error posting journal for overdraft contract : " + e.getLocalizedMessage());
                }
        

                return overdraftSessionRepository.save(overdraftSessionModel);

        //    } else if (overdraftSession.getTransactionType().equals("Repayment")) {
                
        //         repayment calculation / Journal entrys

        //         if (overdraftContract.getTotalPrincipal() < overdraftSession.getAmount()) {
        //             throw new InternalErrorException("Customer overdraft limit exceeded");
        //         } 

        //         overdraftContract.setTotalPrincipal(overdraftContract.getTotalPrincipal() - overdraftSession.getAmount());
        //         overdraftContactRepository.save(overdraftContract);

        //         OverdraftSessionModel overdraftSessionModel = new OverdraftSessionModel();
        //         overdraftSessionModel.setOverdraftId(overdraftContract.getId());
        //         overdraftSessionModel.setPrincipal(overdraftSession.getAmount());
        //         overdraftSessionModel.setAccruedInterest(0.0);
        //         overdraftSessionModel.setTaxesAndCharges(0.0);
        //         overdraftSessionModel.setStatus("ACTIVE");
        //         overdraftSessionModel.setDueDate(new Timestamp(System.currentTimeMillis()));
        //         overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
        //         return overdraftSessionRepository.save(overdraftSessionModel);



            } else {
                throw new InternalErrorException("Invalid transaction type");
            }
        
        } else {
            throw new InternalErrorException("Overdraft contract not found");
        }  

    }
    
    private void postJournalMapping(OverdraftContractModel overdraft, String accessToken, UserProfileDto userProfileDto) {

        String branchCode = "HQ";
        if (userProfileDto != null && userProfileDto.getBranch_code() != null){
            branchCode = extractBranchCode(userProfileDto.getBranch_code().get(0));
        }

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId(),
                    accessToken);
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.OverdraftMapping);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.getDebitLedger().getAccountNumber())
                    .debitNarration("Overdraft mapping | Account number [" + overdraft.getAccountNumber() + "]")
                    .debitAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Overdraft mapping | Account number [" + overdraft.getAccountNumber()  + "]")
                    .creditAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .approvedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId( overdraft.getAccountNumber())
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
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft mapping journal posted | ", response);
        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft mapping journal  | " + overdraft.getMaxPrincipalLimit() + " ", e);
            throw e;
        }
    }

    private void postJournalWithdrawal(OverdraftContractModel overdraft, String accessToken, UserProfileDto userProfileDto) {

        String branchCode = "HQ";
        if (userProfileDto != null && userProfileDto.getBranch_code() != null){
            branchCode = extractBranchCode(userProfileDto.getBranch_code().get(0));
        }

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId(),
                    accessToken);
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.OverdraftUsage);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.getDebitLedger().getAccountNumber())
                    .debitNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber() + "]")
                    .debitAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber()  + "]")
                    .creditAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .approvedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId( overdraft.getAccountNumber())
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
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft withdrawal journal posted | ", response);
        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft withdrawal journal  | " + overdraft.getMaxPrincipalLimit() + " ", e);
            throw e;
        }
    }

    private void postJournalPrincipalRepayment(OverdraftContractModel overdraft, String accessToken, UserProfileDto userProfileDto) {

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId(),
                    accessToken);
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.OverdraftUsage);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.getDebitLedger().getAccountNumber())
                    .debitNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber() + "]")
                    .debitAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber()  + "]")
                    .creditAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .approvedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId( overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(userProfileDto.getBranch())
                    .approvedByBranchCode(userProfileDto.getBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft withdrawal journal posted | ", response);
        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft withdrawal journal  | " + overdraft.getMaxPrincipalLimit() + " ", e);
            throw e;
        }
    }

    private void postJournalInterestRepayment(OverdraftContractModel overdraft, String accessToken, UserProfileDto userProfileDto) {

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId(),
                    accessToken);
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.OverdraftUsage);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.getDebitLedger().getAccountNumber())
                    .debitNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber() + "]")
                    .debitAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber()  + "]")
                    .creditAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .approvedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId( overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(userProfileDto.getBranch())
                    .approvedByBranchCode(userProfileDto.getBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft withdrawal journal posted | ", response);
        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft withdrawal journal  | " + overdraft.getMaxPrincipalLimit() + " ", e);
            throw e;
        }
    }

    private void postJournalPenaltyRepayment(OverdraftContractModel overdraft, String accessToken, UserProfileDto userProfileDto) {

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId(),
                    accessToken);
            AccountingEntryDto accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.OverdraftUsage);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.getDebitLedger().getAccountNumber())
                    .debitNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber() + "]")
                    .debitAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Overdraft withdrawal | Account number [" + overdraft.getAccountNumber()  + "]")
                    .creditAmount(overdraft.getMaxPrincipalLimit())
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .approvedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .loanContractId( overdraft.getAccountNumber())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(userProfileDto.getBranch())
                    .approvedByBranchCode(userProfileDto.getBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(overdraft.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .isFuture(false)
                    .isCrossCurrency(true)
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("Overdraft Creation | Overdraft withdrawal journal posted | ", response);
        } catch (Exception e) {
            log.error("Overdraft Creation | Overdraft withdrawal journal  | " + overdraft.getMaxPrincipalLimit() + " ", e);
            throw e;
        }
    }

}
