package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.OverdraftSessionDto;
import com.bazaratech.seabaas.dto.response.OverDraftResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;
import com.bazaratech.seabaas.model.OverdraftTransactionModel;
import com.bazaratech.seabaas.services.OverdraftService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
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
        //TODO: process PUT request
        return ResponseEntity.ok("Success");
    }

    @GetMapping(value = "/get-all-overdrafts", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftContractModel>> getAllOverDraft(@RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftContracts());
    }

    @GetMapping(value = "/get-overdraft-by-account-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverDraftResponseDto> getOverDraftByAccountUUID(@RequestParam UUID accountUUID, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        OverDraftResponseDto response = new OverDraftResponseDto();
        response.setData(overdraftService.getOverdraftContract(accountUUID));
        response.setActiveSession(overdraftService.getActiveOverdraftSession(accountUUID));

        return ResponseEntity.ok(response); 
    }

    @GetMapping(value = "/get-overdraft-by-customer-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftContractModel>> getOverDraftByCustomerUUID(@RequestParam UUID customerUUID, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftTransactionsPerCustomer(customerUUID)); 
    }

    @GetMapping(value = "/get-overdraft-session-by-overdraft-id", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftSessionModel>> getOverdraftSessionByOverdraftId(@RequestParam UUID overdraftId, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftSessionPreOverdraft(overdraftId)); 
    }

    @PostMapping(value = "/create-overdraft-transaction",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverdraftSessionModel> postOverdraftWithdrawal(@RequestBody OverdraftSessionDto overdraftSession, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return  ResponseEntity.ok(overdraftService.createOverdraftSession(overdraftSession, token, userProfile));
    }

    @GetMapping(value = "/get-transaction-history-by-session-id", produces = MediaType.APPLICATION_JSON_VALUE) 
    public ResponseEntity<List<OverdraftTransactionModel>> getTransactions(@RequestParam UUID overdraftSessionId, @RequestHeader("Authorization") String authorizationHeader) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(overdraftService.getOverdraftTransactions(overdraftSessionId));
    }
    
}
