package com.bazaratech.seabaas.services;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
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
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.OverdraftSessionDto;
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


@Service
public class OverdraftService {
    private final static Logger log = LoggerFactory.getLogger(LoanRepaymentScheduleService.class);
    private final RetrieveProductDetails productDetails;
    private final OverdraftContactRepository overdraftContactRepository;
    private final OverdraftSessionRepository overdraftSessionRepository;
    private final OverdraftTransactionRepository overdraftTransactionRepository;
    private final AccountManagementClient accountManagementClient;
        private final AccountRetrieverClient accountRetrieverClient;

    @Autowired
    public OverdraftService(RetrieveProductDetails productDetails, OverdraftContactRepository overdraftContactRepository, AccountManagementClient accountManagementClient, OverdraftTransactionRepository overdraftTransactionRepository, OverdraftSessionRepository overdraftSessionRepository, AccountRetrieverClient accountRetrieverClient) {
        this.productDetails = productDetails;
        this.overdraftContactRepository = overdraftContactRepository;
        this.accountManagementClient = accountManagementClient;
        this.overdraftTransactionRepository = overdraftTransactionRepository;
        this.overdraftSessionRepository = overdraftSessionRepository;
        this.accountRetrieverClient = accountRetrieverClient;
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
                    overdraftContractModel.setMaxPrincipalLimit(productResponseDto.getResponseData().getMaxLoanPrincipal());
                    overdraftContractModel.setMinPrincipalLimit(productResponseDto.getResponseData().getMinLoanPrincipal());
                    overdraftContractModel.setTotalPrincipal(overdraftContractDto.getOverdraftLimit());
                    overdraftContractModel.setInterestRate(overdraftContractDto.getInterestRate());
                    overdraftContractModel.setTotalAccruedInterest(0.0);
                    overdraftContractModel.setTotalTaxesAndCharges(0.0);
                    overdraftContractModel.setStatus("ACTIVE");
                    overdraftContractModel.setDueDateDuration(overdraftContractDto.getTenorPeriod());
                    overdraftContractModel.setDueDateDurationValue(overdraftContractDto.getTenor());

        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error retreving account details : " + e.getLocalizedMessage());
        }
       

        
        log.info("Overdraft Product Response: {}", productResponseDto);

        if(!productResponseDto.getResponseData().getProductTypeName().equals(ProductTypeEnum.Overdraft.toString())){
            log.error("Overdraft Create | Exception: product not an overdraft product");
            throw new InternalErrorException("Overdraft Create | Exception: product not an overdraft product");
        }

        if (productResponseDto.getResponseData().getMaxLoanPrincipal() < overdraftContractDto.getOverdraftLimit() || productResponseDto.getResponseData().getMinLoanPrincipal() > overdraftContractDto.getOverdraftLimit()){
            log.error("Overdraft Create | Exception: overdraft limit not within product limit range");
            throw new InternalErrorException("Overdraft Create | Exception: overdraft limit not within product limit range");
        }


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

        try {

            token = CommonUtil.prependBearerToAccessToken(token);
            ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient.updateAccount(accountUpdateRequestDto, token);

            if (response.getStatusCode().is2xxSuccessful()) { // Create overdraft contract if account update is successful
                return overdraftContactRepository.save(overdraftContractModel);
            } else {
                throw new InternalErrorException("An error occurred while updating account. Kindly contact systems administrato");
            }
            
        } catch (Exception e) {
            log.error("Overdraft Create | Exception: ", e);
            throw new InternalErrorException(" Error updating account : " + e.getLocalizedMessage());
        }
    }

    public ResponseEntity<String> CancelOverdraftContract(UUID AccountUUID, String token, UserProfileDto userProfileDto) {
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

    public OverdraftSessionModel createOverdraftSession(OverdraftSessionDto overdraftSession, String token, UserProfileDto userProfileDto) {
        OverdraftContractModel overdraftContract = overdraftContactRepository.findByAccountUUIDAndStatus(overdraftSession.getAccountUUID(), "ACTIVE").orElse(null);

        if (overdraftContract == null) {
            throw new InternalErrorException("Overdraft contract not found");
        }

        if (overdraftSession.getTransactionType().equals("Withdrawal")) {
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

            return overdraftSessionRepository.save(overdraftSessionModel);

    //    } else if (overdraftSession.getTransactionType().equals("Repayment")) {
            
            //repayment calculation / Journal entrys

            // if (overdraftContract.getTotalPrincipal() < overdraftSession.getAmount()) {
            //     throw new InternalErrorException("Customer overdraft limit exceeded");
            // } 

            // overdraftContract.setTotalPrincipal(overdraftContract.getTotalPrincipal() - overdraftSession.getAmount());
            // overdraftContactRepository.save(overdraftContract);

            // OverdraftSessionModel overdraftSessionModel = new OverdraftSessionModel();
            // overdraftSessionModel.setOverdraftId(overdraftContract.getId());
            // overdraftSessionModel.setPrincipal(overdraftSession.getAmount());
            // overdraftSessionModel.setAccruedInterest(0.0);
            // overdraftSessionModel.setTaxesAndCharges(0.0);
            // overdraftSessionModel.setStatus("ACTIVE");
            // overdraftSessionModel.setDueDate(new Timestamp(System.currentTimeMillis()));
            // overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
            // return overdraftSessionRepository.save(overdraftSessionModel);



        } else {
            throw new InternalErrorException("Invalid transaction type");
        }

    }

    
}
