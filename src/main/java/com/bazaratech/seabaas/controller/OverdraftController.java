package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.request.OverdraftTransactionDto;
import com.bazaratech.seabaas.dto.response.InnerOverDraftResponseDto;
import com.bazaratech.seabaas.dto.response.OverDraftResponseDto;
import com.bazaratech.seabaas.dto.response.OverDraftTransactionResponseDto;
import com.bazaratech.seabaas.dto.response.RecordDashboardSummaryDto;
import com.bazaratech.seabaas.services.OverdraftService;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.model.lms.OverdraftContractModel;
import com.bazaratech.seabaas.model.lms.OverdraftSessionModel;
import com.bazaratech.seabaas.model.lms.OverdraftTransactionModel;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.checkerframework.checker.units.qual.m;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
    private final CommonUtil commonUtil;

    public OverdraftController(OverdraftService overdraftService, RetrieveUserDetailsService retrieveUserDetailsService,
            CommonUtil commonUtil) {
        this.overdraftService = overdraftService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.commonUtil = commonUtil;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('AUTHORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS') or "
            +
            "hasAuthority('AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS')")
    @PostMapping(value = "/create-contract", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverdraftContractModel> createOverdraftContract(
            @RequestBody @Valid OverdraftContractDto overdraftContractDto) {

        return ResponseEntity.ok(overdraftService.createOverdraftContract(overdraftContractDto));

    }

    @DeleteMapping(value = "/cancel-contract/{accountUUID}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> cancelContract(@PathVariable UUID accountUUID) {

        try {
            overdraftService.cancelOverdraftContract(accountUUID);
        } catch (Exception e) {
            log.error("Error cancelling overdraft contract: ", e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }

        return ResponseEntity.ok("Success");
    }

    @PutMapping(value = "/manual-reactivation/{overdraftId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> manualReactivation(@PathVariable UUID overdraftId,
            @RequestParam(name = "reactivationReason") String reactivationReason) {

        try {
            overdraftService.manualReactivation(overdraftId, reactivationReason);
        } catch (Exception e) {
            log.error("Error reactivating overdraft contract: ", e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }

        return ResponseEntity.ok("Success");
    }

    @PutMapping(value = "/update-contract/{overdraftId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> updateOverdraftContract(
            @PathVariable UUID overdraftId,
            @RequestBody @Valid OverdraftContractDto overdraftContractDto) {

        try {
            overdraftService.UpdateOverdraftContract(overdraftContractDto, overdraftId);
        } catch (Exception e) {
            log.error("Error updating overdraft contract: ", e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }

        return ResponseEntity.ok("Success");
    }

    @GetMapping(value = "/get-all-overdrafts", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<OverdraftContractModel>> getAllOverDraft(
            @RequestParam(name = "approvedBy", defaultValue = "SYSTEM_WIDE") String approvedBy,
            @RequestParam(name = "createdBy", defaultValue = "SYSTEM_WIDE") String createdBy,
            @RequestParam(name = "search") String accountNumber,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {
        return ResponseEntity.ok(overdraftService.getOverdraftContracts(CommonUtil.pageable(page, size), accountNumber,
                approvedBy, createdBy));
    }

    @GetMapping(value = "dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RecordDashboardSummaryDto> getOverdraftDashboard() {
        return ResponseEntity.ok(overdraftService.getOverdraftDashboard());
    }

    @GetMapping(value = "/get-overdraft-by-account-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverDraftResponseDto> getOverDraftByAccountUUID(@RequestParam UUID accountUUID) {
        long daysLate = 0;

        OverdraftContractModel overdraftContract = overdraftService.getLatestOverdraftContract(accountUUID);

        OverDraftResponseDto response = new OverDraftResponseDto();

        if (overdraftContract == null || overdraftContract.getId() == null) {
            log.info("Overdraft contract not found: ", accountUUID);
            return ResponseEntity.ok(response);
        }

        Optional<OverdraftSessionModel> activeOverdraftSession = overdraftService.getActiveOverdraftSession(accountUUID);

        InnerOverDraftResponseDto innerResponse = new InnerOverDraftResponseDto();
        innerResponse.setContractId(overdraftContract.getId());
        innerResponse.setOverdraftProduct(overdraftContract.getProductName());
        innerResponse.setStatus(overdraftContract.getStatus());
        innerResponse.setAccountNumber(overdraftContract.getAccountNumber());
        innerResponse.setOverdraftLimit(overdraftContract.getMaxPrincipalLimit());
        innerResponse.setInterest(overdraftContract.getInterestRate());
        innerResponse.setCurrency(overdraftContract.getCurrency());
        innerResponse.setAccountName(overdraftContract.getAccountName());
        innerResponse.setInterestRate(overdraftContract.getInterestRate());
        innerResponse.setExpiryDate(overdraftContract.getExpiryDate());
        innerResponse.setInitiatedById(overdraftContract.getCustomerId());
        innerResponse.setInitiatedByName(overdraftContract.getAccountName());
        innerResponse.setApprovedById(overdraftContract.getApprovedById());
        innerResponse.setApprovedByName(overdraftContract.getApprovedByName());
        innerResponse.setDateCreated(overdraftContract.getDateCreated());
        innerResponse.setDateUpdated(overdraftContract.getDateUpdated());
        innerResponse.setProductId(overdraftContract.getProductId());
        innerResponse.setTenorDueDate(overdraftContract.getTenorDate());
        innerResponse.setTenorPeriod(overdraftContract.getDueDateDuration());
        innerResponse.setTenorValue(overdraftContract.getDueDateDurationValue());
        innerResponse.setOverdraftRolloverSpecification(overdraftContract.getOverdraftRolloverSpecification());
        innerResponse.setInterestBalance(activeOverdraftSession.map(OverdraftSessionModel::getAccruedInterest).orElse(BigDecimal.ZERO));


        try {

            AccountRetrieverResponseDto accountRetrieverResponseDto = commonUtil
                    .fetchAccountDetails(overdraftContract.getAccountNumber());
            innerResponse.setPrincipalBalance(accountRetrieverResponseDto.getValue().getOverDraftLimit());
            innerResponse.setAmountOverdrown(overdraftContract.getMaxPrincipalLimit()
                    .subtract(accountRetrieverResponseDto.getValue().getOverDraftLimit()));

        } catch (Exception e) {
            log.error("Error getting customer name: ", e);
            response.setStatus("Failed");
            response.setMessage("Error getting account details " + e.getLocalizedMessage());
            return ResponseEntity.badRequest().body(response);
        }

        if (activeOverdraftSession.isPresent()) {
            OverdraftSessionModel session = activeOverdraftSession.get();
            BigDecimal totalAmount = session.getPrincipal().add(session.getAccruedInterest())
                    .add(session.getTaxesAndCharges()).add(session.getPenalty());
            BigDecimal totalPaid = session.getPrincipalPaid().add(session.getInterestPaid())
                    .add(session.getTaxesAndChargesPaid()).add(session.getPenaltyPaid());

            if (session.getDueDate().isBefore(LocalDate.now())) {
                daysLate = ChronoUnit.DAYS.between(session.getDueDate(), LocalDate.now());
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

        response.setStatus("Success");
        response.setMessage("Overdraft contract found");
        response.setOverdraftData(innerResponse);
        response.setOverdraftSessions(overdraftService.getOverdraftSessionPreOverdraft(overdraftContract.getId()));

        return ResponseEntity.ok(response);
    }

    @GetMapping(value = "/get-overdraft-by-customer-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftContractModel>> getOverDraftByCustomerUUID(@RequestParam UUID customerUUID,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        return ResponseEntity
                .ok(overdraftService.getOverdraftContractsPerCustomer(customerUUID, CommonUtil.pageable(page, size)));

    }

    @GetMapping(value = "/get-overdraft-session-by-overdraft-id", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftSessionModel>> getOverdraftSessionByOverdraftId(
            @RequestParam UUID overdraftId) {

        return ResponseEntity.ok(overdraftService.getOverdraftSessionPreOverdraft(overdraftId));
    }

    @PostMapping(value = "/overdraft-transaction-notification", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverdraftSessionModel> postOverdraftWithdrawal(
            @RequestBody OverdraftTransactionDto overdraftSession) {
        return ResponseEntity.ok(overdraftService.registerOverdraftTransaction(overdraftSession));
    }

    @GetMapping(value = "/get-transaction-history-by-session-id", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<OverdraftTransactionModel>> getTransactions(@RequestParam UUID overdraftSessionId) {

        return ResponseEntity.ok(overdraftService.getOverdraftTransactions((overdraftSessionId)));
    }

    @GetMapping(value = "/get-transaction-history-by-contract-id", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OverDraftTransactionResponseDto> getTransactionsByContract(
            @RequestParam UUID overdraftContractId,

            @RequestParam(value = "startDate", required = false) LocalDateTime startDate,
            @RequestParam(value = "endDate", required = false) LocalDateTime endDate) {

        return ResponseEntity
                .ok(overdraftService.getOverdraftTransactionsByContract(overdraftContractId, startDate, endDate));
    }

}
