package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.OverdraftTransactionDto;
import com.bazaratech.seabaas.dto.response.InnerOverDraftResponseDto;
import com.bazaratech.seabaas.dto.response.OverDraftResponseDto;
import com.bazaratech.seabaas.dto.response.RecordDashboardSummaryDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;
import com.bazaratech.seabaas.model.OverdraftTransactionModel;
import com.bazaratech.seabaas.services.OverdraftService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.checkerframework.checker.units.qual.s;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.data.repository.query.Param;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;


@Tag(name = "Overdraft", description = "Overdraft services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/overdraft")
public class OverdraftController {

    private final OverdraftService overdraftService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public OverdraftController(OverdraftService overdraftService, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.overdraftService = overdraftService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @PostMapping(value = "/create-contract", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverdraftContractModel> createOverdraftContract(
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid OverdraftContractDto overdraftContractDto,
            HttpServletRequest httpServletRequest) {   

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        CommonUtil.validateThatUserHasTheLoanAuthorizerAuthority(userProfile);

        return ResponseEntity.ok(overdraftService.CreateOverdraftContract(overdraftContractDto, userProfile, token));
                   
    }

    @DeleteMapping(value = "/cancel-contract/{accountUUID}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> putMethodName(@PathVariable UUID accountUUID,  @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        try {
           overdraftService.CancelOverdraftContract(accountUUID, authorizationHeader, userProfile);
        } catch (Exception e) {
            log.error("Error cancelling overdraft contract: ", e);
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.ok("Success");
    }

    @PutMapping(value = "/update-contract/{overdraftId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> updateOverdraftContract(
            @PathVariable UUID overdraftId,
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid OverdraftContractDto overdraftContractDto,
            HttpServletRequest httpServletRequest) {   

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        try {
            overdraftService.UpdateOverdraftContract(overdraftContractDto, overdraftId);   
        } catch (Exception e) {
            log.error("Error updating overdraft contract: ", e);
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.ok("Success");       
    }

    @GetMapping(value = "/get-all-overdrafts", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<OverdraftContractModel>> getAllOverDraft(
        @RequestHeader("Authorization") String authorizationHeader,
        @RequestParam(name = "approvedBy", defaultValue = "SYSTEM_WIDE") String approvedBy,
        @RequestParam(name = "createdBy", defaultValue = "SYSTEM_WIDE") String createdBy,
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "50") int size) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftContracts(CommonUtil.pageable(page,size), approvedBy, createdBy, userProfile));
    }

    @GetMapping(value = "dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RecordDashboardSummaryDto> getOverdraftDashboard(@RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftDashboard(userProfile));
    }

    @GetMapping(value = "/get-overdraft-by-account-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverDraftResponseDto> getOverDraftByAccountUUID(@RequestParam UUID accountUUID, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        long daysLate = 0;

        OverdraftContractModel overdraftContract = overdraftService.getOverdraftContract(accountUUID, "ACTIVE");

        OverDraftResponseDto response = new OverDraftResponseDto();

        if (overdraftContract == null || overdraftContract.getId() == null){
            log.info("Overdraft contract not found: ", accountUUID);
            return ResponseEntity.ok(response);
        } 

        Optional<OverdraftSessionModel> activeOverdraft = overdraftService.getActiveOverdraftSession(accountUUID);

        InnerOverDraftResponseDto innerResponse = new InnerOverDraftResponseDto();
        innerResponse.setOverdraftProduct(overdraftContract.getProductName());
        innerResponse.setStatus(overdraftContract.getStatus());
        innerResponse.setAccountNumber(overdraftContract.getAccountNumber());
        innerResponse.setOverdraftLimit(overdraftContract.getMaxPrincipalLimit());
        innerResponse.setAmountOverdrown(overdraftContract.getTotalPrincipal());
        innerResponse.setInterest(overdraftContract.getInterestRate());
        innerResponse.setPrincipalBalance(overdraftContract.getMaxPrincipalLimit().subtract(overdraftContract.getTotalPrincipal()));
        innerResponse.setCurrency(overdraftContract.getCurrency());
        innerResponse.setAccountName(overdraftContract.getAccountName());
        innerResponse.setInterestRate(overdraftContract.getInterestRate());
        innerResponse.setExpiryDate(overdraftContract.getExpiryDate());
        innerResponse.setInitiatedById(overdraftContract.getCustomerId());
        innerResponse.setInitiatedByName(overdraftContract.getAccountName());
        innerResponse.setApprovedById(overdraftContract.getCustomerId());
        innerResponse.setApprovedByName(overdraftContract.getAccountName());
        innerResponse.setDateCreated(overdraftContract.getDateCreated());
        innerResponse.setDateUpdated(overdraftContract.getDateUpdated());


        if (activeOverdraft.isPresent()) {
            OverdraftSessionModel session = activeOverdraft.get();
            BigDecimal totalAmount = session.getPrincipal().add(session.getAccruedInterest()).add(session.getTaxesAndCharges()).add(session.getPenalty());
            BigDecimal totalPaid = session.getPrincipalPaid().add(session.getInterestPaid()).add(session.getTaxesAndChargesPaid()).add(session.getPenaltyPaid());

            if(session.getDueDate().isBefore(LocalDateTime.now())){
                 daysLate = ChronoUnit.DAYS.between(session.getDueDate(), LocalDateTime.now());
            }
            
            innerResponse.setTotalRepayment(totalAmount);
            innerResponse.setAmountPaid(totalPaid);
            innerResponse.setOutstandingBalance(totalAmount.subtract(totalPaid));
            innerResponse.setPenaltyDue(session.getPenalty().subtract(session.getPenaltyPaid()));
            innerResponse.setDaysLate(daysLate);
            innerResponse.setInterestBalance(session.getAccruedInterest().subtract(session.getInterestPaid()));
        } else {
            innerResponse.setTotalRepayment(BigDecimal.ZERO);
            innerResponse.setAmountPaid(BigDecimal.ZERO);
            innerResponse.setOutstandingBalance(BigDecimal.ZERO);
            innerResponse.setPenaltyDue(BigDecimal.ZERO);
            innerResponse.setDaysLate(daysLate);
            innerResponse.setInterestBalance(BigDecimal.ZERO);
        }
        
        response.setOverdraftData(innerResponse);
        response.setOverdraftSessions(overdraftService.getOverdraftSessionPreOverdraft(overdraftContract.getId()));


        return ResponseEntity.ok(response); 
    }

    @GetMapping(value = "/get-overdraft-by-customer-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftContractModel>> getOverDraftByCustomerUUID(@RequestParam UUID customerUUID, 
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "50") int size,
        @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        
        return ResponseEntity.ok(overdraftService.getOverdraftTransactionsPerCustomer(customerUUID, CommonUtil.pageable(page,size))); 
    }

    @GetMapping(value = "/get-overdraft-session-by-overdraft-id", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftSessionModel>> getOverdraftSessionByOverdraftId(@RequestParam UUID overdraftId, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftSessionPreOverdraft(overdraftId)); 
    }

    @PostMapping(value = "/overdraft-transaction-notification",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverdraftSessionModel> postOverdraftWithdrawal(@RequestBody OverdraftTransactionDto overdraftSession) {
        return  ResponseEntity.ok(overdraftService.registerOverdraftTransaction(overdraftSession));
    }

    @GetMapping(value = "/get-transaction-history-by-session-id", produces = MediaType.APPLICATION_JSON_VALUE) 
    public ResponseEntity<List<OverdraftTransactionModel>> getTransactions(@RequestParam UUID overdraftSessionId, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftTransactions(overdraftSessionId));
    }

    
}
