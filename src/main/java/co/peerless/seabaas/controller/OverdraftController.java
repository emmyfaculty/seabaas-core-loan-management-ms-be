//package co.peerless.seabaas.controller;
//
//import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
//import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
//import co.peerless.seabaas.dto.request.OverdraftContractDto;
//import co.peerless.seabaas.dto.request.OverdraftInterestRateDto;
//import co.peerless.seabaas.dto.request.OverdraftTransactionDto;
//import co.peerless.seabaas.dto.response.InnerOverDraftResponseDto;
//import co.peerless.seabaas.dto.response.OverDraftResponseDto;
//import co.peerless.seabaas.dto.response.OverDraftTransactionResponseDto;
//import co.peerless.seabaas.dto.response.RecordDashboardSummaryDto;
//import co.peerless.seabaas.model.lms.OverdraftContractModel;
//import co.peerless.seabaas.model.lms.OverdraftSessionModel;
//import co.peerless.seabaas.model.lms.OverdraftTransactionModel;
//import co.peerless.seabaas.services.OverdraftService;
//import co.peerless.seabaas.util.CommonUtil;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import jakarta.validation.Valid;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.propertyeditors.UUIDEditor;
//import org.springframework.data.domain.Page;
//import org.springframework.http.MediaType;
//import org.springframework.http.ResponseEntity;
//import org.springframework.security.access.prepost.PreAuthorize;
//import org.springframework.web.bind.WebDataBinder;
//import org.springframework.web.bind.annotation.CrossOrigin;
//import org.springframework.web.bind.annotation.DeleteMapping;
//import org.springframework.web.bind.annotation.GetMapping;
//import org.springframework.web.bind.annotation.InitBinder;
//import org.springframework.web.bind.annotation.PathVariable;
//import org.springframework.web.bind.annotation.PostMapping;
//import org.springframework.web.bind.annotation.PutMapping;
//import org.springframework.web.bind.annotation.RequestBody;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.RequestParam;
//import org.springframework.web.bind.annotation.RestController;
//
//import java.math.BigDecimal;
//import java.time.LocalDate;
//import java.time.LocalDateTime;
//import java.time.temporal.ChronoUnit;
//import java.util.List;
//import java.util.Optional;
//import java.util.UUID;
//
///**
// * Defines an API for Overdraft
// */
//@Tag(name = "Overdraft", description = "Overdraft services API")
//@CrossOrigin
//@RestController
//@RequestMapping("/api/v1/overdraft")
//public class OverdraftController {
//
//    private final OverdraftService overdraftService;
//    private final RetrieveUserDetailsService retrieveUserDetailsService;
//    private final Logger log = LoggerFactory.getLogger(this.getClass());
//    private final CommonUtil commonUtil;
////    @Autowired
////    private LoggerUtil log;
//
//    public OverdraftController(OverdraftService overdraftService, RetrieveUserDetailsService retrieveUserDetailsService,
//            CommonUtil commonUtil) {
//        this.overdraftService = overdraftService;
//        this.retrieveUserDetailsService = retrieveUserDetailsService;
//        this.commonUtil = commonUtil;
//    }
//
//    @InitBinder
//    public void initBinder(WebDataBinder binder) {
//        binder.registerCustomEditor(UUID.class, new UUIDEditor());
//    }
//
//    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('AUTHORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS') or "
//            +
//            "hasAuthority('AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS')")
//    @PostMapping(value = "/create-contract", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<OverdraftContractModel> createOverdraftContract(
//            @RequestBody @Valid OverdraftContractDto overdraftContractDto) {
//
//        return ResponseEntity.ok(overdraftService.createOverdraftContract(overdraftContractDto));
//
//    }
//
//    /**
//     * Defines an endpoint to cancel a contract associated with the specified account UUID.
//     * This endpoint allows the client to cancel a contract by providing the unique identifier of the account
//     * (accountUUID). The operation will deactivate or terminate the contract associated with the account,
//     * depending on the business rules of the system.
//     *
//     * @param accountUUID The unique identifier of the account whose contract is to be canceled.
//     *
//     * @return A {@link ResponseEntity} containing a message as a {@link String}.
//     **/
//    @DeleteMapping(value = "/cancel-contract/{accountUUID}", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<String> cancelContract(@PathVariable UUID accountUUID) {
//
//        try {
//            overdraftService.cancelOverdraftContract(accountUUID);
//        } catch (Exception e) {
//            log.error("Error cancelling overdraft contract: ", e);
//            return ResponseEntity.badRequest().body(e.getMessage());
//        }
//
//        return ResponseEntity.ok("Success");
//    }
//
//    /**
//     * Defines an endpoint to manually reactivate an overdraft account.
//     * This endpoint allows the client to manually reactivate an overdraft account using the specified `overdraftId`
//     * and a reason for reactivation. The reactivation process may involve re-enabling the overdraft feature for an account
//     * that was previously deactivated, expired or closed.
//     *
//     * @param overdraftId The unique identifier (UUID) of the overdraft account to be reactivated.
//     * @param reactivationReason A reason for the manual reactivation of the overdraft, provided as a query parameter
//     *                           in the request.
//     *
//     * @return A {@link ResponseEntity} containing a {@link String} message.
//     **/
//    @PutMapping(value = "/manual-reactivation/{overdraftId}", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<String> manualReactivation(@PathVariable UUID overdraftId,
//            @RequestParam(name = "reactivationReason") String reactivationReason) {
//
//        try {
//            overdraftService.manualReactivation(overdraftId, reactivationReason);
//        } catch (Exception e) {
//            log.error("Error reactivating overdraft contract: ", e);
//            return ResponseEntity.badRequest().body(e.getMessage());
//        }
//
//        return ResponseEntity.ok("Success");
//    }
//
//    /**
//     * Defines an endpoint to update the details of an overdraft contract.
//     * This endpoint allows the client to update the details of an existing overdraft contract. The contract is identified
//     * by the `overdraftId`, and the new contract details are provided in the request body in the form of an
//     * {@link OverdraftContractDto}. The request is validated to ensure all required fields are provided and valid.
//     *
//     * @param overdraftId The unique identifier (UUID) of the overdraft contract to be updated.
//     * @param overdraftContractDto The {@link OverdraftContractDto} object containing the new contract details to update.
//     *                             This may include fields such as the overdraft limit, interest rate, repayment terms,
//     *                             etc.
//     *
//     * @return A {@link ResponseEntity} containing a {@link String} message.
//     **/
//    @PutMapping(value = "/update-contract/{overdraftId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<String> updateOverdraftContract(
//            @PathVariable UUID overdraftId,
//            @RequestBody @Valid OverdraftContractDto overdraftContractDto) {
//
//        try {
//            overdraftService.UpdateOverdraftContract(overdraftContractDto, overdraftId);
//        } catch (Exception e) {
//            log.error("Error updating overdraft contract: ", e);
//            return ResponseEntity.badRequest().body(e.getMessage());
//        }
//
//        return ResponseEntity.ok("Success");
//    }
//    /**
//     * Defines an endpoint to update the details of an overdraft interest rate.
//     * This endpoint allows the client to update the details of an existing overdraft interest rate. The contract is identified
//     * by the `overdraftId`, and the new interest rate details are provided in the request body in the form of an
//     * {@link OverdraftInterestRateDto}. The request is validated to ensure all required fields are provided and valid.
//     *
//     * @param overdraftId The unique identifier (UUID) of the overdraft contract to be updated.
//     * @param overdraftInterestRateDto The {@link OverdraftInterestRateDto} object containing the new contract interest rate to update.
//     *                             This include the interest rate field only.
//     *
//     *
//     * @return A {@link ResponseEntity} containing a {@link String} message.
//     **/
//    @PutMapping(value = "/update-interest-rate/{overdraftId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<String> updateOverdraftInterestRate(
//            @PathVariable UUID overdraftId,
//            @RequestBody @Valid OverdraftInterestRateDto overdraftInterestRateDto
//            ){
//        try{
//            overdraftService.updateOverdraftInterestRate(overdraftInterestRateDto.getInterestRate(), overdraftId);
//        }catch (Exception e){
//            log.error("Error updating overdraft interest rate: ", e);
//            return ResponseEntity.badRequest().body(e.getMessage());
//        }
//        return ResponseEntity.ok("Interest rate updated successfully");
//    }
//
//    /**
//     * Defines an endpoint to retrieve a paginated list of overdraft contracts based on search criteria.
//     *
//     * This endpoint allows clients to retrieve all overdraft contracts that match the specified criteria, such as
//     * `approvedBy`, `createdBy`, and `accountNumber`. The result is returned as a paginated list, where clients can
//     * specify the page number and the size of the page to control the amount of data returned.
//     *
//     * @param approvedBy The user that approved the overdraft contract. Default value is `"SYSTEM_WIDE"`.
//     * @param createdBy The user or system that created the overdraft contract. Default value is `"SYSTEM_WIDE"`.
//     * @param accountNumber The account number associated with the overdraft contract.
//     * @param page The page number for pagination. Default value is `0` (the first page).
//     * @param size The size of each page for pagination. Default value is `50`.
//     *
//     * @return A {@link ResponseEntity} containing a paginated list of {@link OverdraftContractModel} objects wrapped
//     *         in a {@link Page} object. The response will include only those overdraft contracts that match the given
//     *         search criteria.
//     **/
//    @GetMapping(value = "/get-all-overdrafts", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<Page<OverdraftContractModel>> getAllOverDraft(
//            @RequestParam(name = "approvedBy", defaultValue = "SYSTEM_WIDE") String approvedBy,
//            @RequestParam(name = "createdBy", defaultValue = "SYSTEM_WIDE") String createdBy,
//            @RequestParam(name = "search") String accountNumber,
//            @RequestParam(name = "page", defaultValue = "0") int page,
//            @RequestParam(name = "size", defaultValue = "50") int size) {
//        return ResponseEntity.ok(overdraftService.getOverdraftContracts(CommonUtil.overdraftPageable(page, size), accountNumber,
//                approvedBy, createdBy));
//    }
//
//    @GetMapping(value = "dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<RecordDashboardSummaryDto> getOverdraftDashboard() {
//        return ResponseEntity.ok(overdraftService.getOverdraftDashboard());
//    }
//
//    /**
//     * Endpoint to retrieve overdraft details by account UUID.
//     *
//     * This endpoint allows clients to retrieve overdraft details for a specific account identified by its unique
//     * `accountUUID`. The response contains details of the overdraft contract associated with the given account.
//     *
//     * @param accountUUID The unique identifier (UUID) of the account for which the overdraft details are being requested.
//     *
//     * @return A {@link ResponseEntity} containing an {@link OverDraftResponseDto} with the overdraft details associated
//     *         with the provided `accountUUID`.
//     **/
//    @GetMapping(value = "/get-overdraft-by-account-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<OverDraftResponseDto> getOverDraftByAccountUUID(@RequestParam UUID accountUUID) {
//        long daysLate = 0;
//
//        OverdraftContractModel overdraftContract = overdraftService.getLatestOverdraftContract(accountUUID);
//
//        OverDraftResponseDto response = new OverDraftResponseDto();
//
//        if (overdraftContract == null || overdraftContract.getId() == null) {
//            log.info("Overdraft contract not found: ", accountUUID);
//            return ResponseEntity.ok(response);
//        }
//
//        Optional<OverdraftSessionModel> activeOverdraftSession = overdraftService.getActiveOverdraftSession(accountUUID);
//
//        InnerOverDraftResponseDto innerResponse = new InnerOverDraftResponseDto();
//        innerResponse.setContractId(overdraftContract.getId());
//        innerResponse.setOverdraftProduct(overdraftContract.getProductName());
//        innerResponse.setStatus(overdraftContract.getStatus());
//        innerResponse.setAccountNumber(overdraftContract.getAccountNumber());
//        innerResponse.setOverdraftLimit(overdraftContract.getMaxPrincipalLimit());
//        innerResponse.setInterest(overdraftContract.getInterestRate());
//        innerResponse.setCurrency(overdraftContract.getCurrency());
//        innerResponse.setAccountName(overdraftContract.getAccountName());
//        innerResponse.setInterestRate(overdraftContract.getInterestRate());
//        innerResponse.setExpiryDate(overdraftContract.getExpiryDate());
//        innerResponse.setInitiatedById(overdraftContract.getCustomerId());
//        innerResponse.setInitiatedByName(overdraftContract.getAccountName());
//        innerResponse.setApprovedById(overdraftContract.getApprovedById());
//        innerResponse.setApprovedByName(overdraftContract.getApprovedByName());
//        innerResponse.setDateCreated(overdraftContract.getDateCreated());
//        innerResponse.setDateUpdated(overdraftContract.getDateUpdated());
//        innerResponse.setProductId(overdraftContract.getProductId());
//        innerResponse.setTenorDueDate(overdraftContract.getTenorDate());
//        innerResponse.setTenorPeriod(overdraftContract.getDueDateDuration());
//        innerResponse.setTenorValue(overdraftContract.getDueDateDurationValue());
//        innerResponse.setOverdraftRolloverSpecification(overdraftContract.getOverdraftRolloverSpecification());
//        innerResponse.setInterestBalance(activeOverdraftSession.map(OverdraftSessionModel::getAccruedInterest).orElse(BigDecimal.ZERO));
//
//
//        try {
//
//            AccountRetrieverResponseDto accountRetrieverResponseDto = commonUtil
//                    .fetchAccountDetails(overdraftContract.getAccountNumber());
//            log.info("Overdraft account number Account: ", overdraftContract.getAccountNumber());
//            BigDecimal overdraftBalance = overdraftService.getAccountOverdraftBalance(overdraftContract.getAccountNumber());
//            if (accountRetrieverResponseDto.getValue().getOverDraftLimit().compareTo(BigDecimal.ZERO) > 0) {
//                innerResponse.setPrincipalBalance(accountRetrieverResponseDto.getValue().getOverDraftLimit().subtract(overdraftBalance));
//            } else {
//                innerResponse.setPrincipalBalance(BigDecimal.ZERO);
//            }
//            innerResponse.setAmountOverdrawn(overdraftBalance);
//
//        } catch (Exception e) {
//            log.error("Error getting customer name: ", e);
//            response.setStatus("Failed");
//            response.setMessage("Error getting account details " + e.getLocalizedMessage());
//            return ResponseEntity.badRequest().body(response);
//        }
//
//        if (activeOverdraftSession.isPresent()) {
//            OverdraftSessionModel session = activeOverdraftSession.get();
//            BigDecimal totalAmount = session.getPrincipal().add(session.getAccruedInterest())
//                    .add(session.getTaxesAndCharges()).add(session.getPenalty());
//            BigDecimal totalPaid = session.getPrincipalPaid().add(session.getInterestPaid())
//                    .add(session.getTaxesAndChargesPaid()).add(session.getPenaltyPaid());
//
//            if (session.getDueDate().isBefore(LocalDate.now())) {
//                daysLate = ChronoUnit.DAYS.between(session.getDueDate(), LocalDate.now());
//            }
//
//            innerResponse.setTotalRepayment(totalAmount);
//            innerResponse.setAmountPaid(totalPaid);
//            innerResponse.setOutstandingBalance(totalAmount.subtract(totalPaid));
//            innerResponse.setPenaltyDue(session.getPenalty().subtract(session.getPenaltyPaid()));
//            innerResponse.setDaysLate(daysLate);
//            innerResponse.setInterestBalance(session.getAccruedInterest().subtract(session.getInterestPaid()));
//        } else {
//            innerResponse.setTotalRepayment(BigDecimal.ZERO);
//            innerResponse.setAmountPaid(BigDecimal.ZERO);
//            innerResponse.setOutstandingBalance(BigDecimal.ZERO);
//            innerResponse.setPenaltyDue(BigDecimal.ZERO);
//            innerResponse.setDaysLate(daysLate);
//            innerResponse.setInterestBalance(BigDecimal.ZERO);
//        }
//
//        response.setStatus("Success");
//        response.setMessage("Overdraft contract found");
//        response.setOverdraftData(innerResponse);
//        response.setOverdraftSessions(overdraftService.getOverdraftSessionPreOverdraft(overdraftContract.getId()));
//
//        return ResponseEntity.ok(response);
//    }
//
//    /**
//     * Defines an endpoint to retrieve a paginated list of overdraft contracts by customer UUID.
//     *
//     * This endpoint allows clients to retrieve a list of overdraft contracts associated with a specific customer,
//     * identified by their unique `customerUUID`. The result is returned as a paginated list, where clients can specify
//     * the page number and the size of the page to control the amount of data returned.
//     *
//     * @param customerUUID The unique identifier (UUID) of the customer whose overdraft contracts are being requested.
//     * @param page The page number for pagination. Default value is `0` (the first page).
//     * @param size The size of each page for pagination. Default value is `50`.
//     *
//     * @return A {@link ResponseEntity} containing a list of {@link OverdraftContractModel} objects wrapped in a
//     *         {@link List}. The response will include only those overdraft contracts associated with the given `customerUUID`.
//     **/
//    @GetMapping(value = "/get-overdraft-by-customer-uuid", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<List<OverdraftContractModel>> getOverDraftByCustomerUUID(@RequestParam UUID customerUUID,
//            @RequestParam(name = "page", defaultValue = "0") int page,
//            @RequestParam(name = "size", defaultValue = "50") int size) {
//
//        return ResponseEntity
//                .ok(overdraftService.getOverdraftContractsPerCustomer(customerUUID, CommonUtil.overdraftPageable(page, size)));
//
//    }
//
//    /**
//     * Defines an endpoint to retrieve overdraft session details by overdraft ID.
//     *
//     * This endpoint allows clients to retrieve a list of overdraft sessions associated with a specific overdraft
//     * identified by its `overdraftId`. Each overdraft session represents a separate interaction or event related to the
//     * overdraft, such as a withdrawal or adjustment.
//     *
//     * @param overdraftId The unique identifier (UUID) of the overdraft whose sessions are being requested.
//     *
//     * @return A {@link ResponseEntity} containing a list of {@link OverdraftSessionModel} objects. Each object contains
//     *         details about an overdraft session associated with the provided `overdraftId`. If no sessions are found for
//     *         the given overdraft, an empty list will be returned.
//     **/
//    @GetMapping(value = "/get-overdraft-session-by-overdraft-id", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<List<OverdraftSessionModel>> getOverdraftSessionByOverdraftId(
//            @RequestParam UUID overdraftId) {
//
//        return ResponseEntity.ok(overdraftService.getOverdraftSessionPreOverdraft(overdraftId));
//    }
//
//    /**
//     * Defines an endpoint to notify and record an overdraft transaction, such as a withdrawal or deposit.
//     * This endpoint allows clients to send notifications about overdraft transactions, such as withdrawals or deposit,
//     * to the system. When a transaction occurs on an overdraft account, the system records this as an overdraft session.
//     *
//     * @param overdraftSession The details of the overdraft transaction encapsulated in a DTO.
//     *
//     * @return A {@link ResponseEntity} containing an {@link OverdraftSessionModel} object representing the overdraft session
//     *         created or updated as a result of the transaction notification.
//     **/
//    @PostMapping(value = "/overdraft-transaction-notification", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<OverdraftSessionModel> postOverdraftWithdrawal(
//            @RequestBody OverdraftTransactionDto overdraftSession) {
//        return ResponseEntity.ok(overdraftService.registerOverdraftTransaction(overdraftSession));
//    }
//
//    /**
//     * Defines an endpoint to retrieve the transaction history for a specific overdraft session.
//     * This endpoint allows clients to fetch the list of transactions associated with a specific overdraft session.
//     * The overdraft session is identified by its unique session ID. The returned list contains details of each
//     * transaction, including the transaction amount, type, date, etc.
//     *
//     * @param overdraftSessionId The unique identifier of the overdraft session whose transaction history is being requested.
//     *
//     * @return A {@link ResponseEntity} containing a list of {@link OverdraftTransactionModel} objects, each representing
//     *         a transaction in the specified overdraft session.
//     **/
//    @GetMapping(value = "/get-transaction-history-by-session-id", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<List<OverdraftTransactionModel>> getTransactions(@RequestParam UUID overdraftSessionId) {
//
//        return ResponseEntity.ok(overdraftService.getOverdraftTransactions((overdraftSessionId)));
//    }
//
//    @GetMapping(value = "/get-transaction-history-by-contract-id", produces = MediaType.APPLICATION_JSON_VALUE)
//    public ResponseEntity<OverDraftTransactionResponseDto> getTransactionsByContract(
//            @RequestParam UUID overdraftContractId,
//
//            @RequestParam(value = "startDate", required = false) LocalDateTime startDate,
//            @RequestParam(value = "endDate", required = false) LocalDateTime endDate) {
//
//        return ResponseEntity
//                .ok(overdraftService.getOverdraftTransactionsByContract(overdraftContractId, startDate, endDate));
//    }
//
//}
