package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
import com.bazaratech.seabaas.services.LoanService;

import feign.Param;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Loan-Management", description = "Loan Management APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans")
public class LoanController {
    private final LoanService loanService;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }
    @Autowired
    public LoanController(LoanService loanService, LoanRepaymentScheduleService loanRepaymentScheduleService) {
        this.loanService = loanService;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
    }

    @Operation(summary = "Create a new Loan", tags = { "Loan-Management", "post" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = LoanDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> create(@RequestBody LoanDto loan){
        return ResponseEntity.ok(loanService.createLoan(loan));
    }

    @Operation(summary = "Save a Loan Draft", tags = { "Loan-Management", "post" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = LoanDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })

    @PostMapping(value = "/save-draft" ,consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> createLoanDraft(@RequestBody LoanDto loan){
        return ResponseEntity.ok(loanService.createLoanDraft(loan));
    }

    @Operation(summary = "Request for loan approval", tags = { "Loan-Management", "post" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = LoanDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/confirm-approval/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> requestApproval(@PathVariable UUID loanId, @RequestBody LoanDto loanUpdate){
        return ResponseEntity.ok(loanService.approveLoan(loanId, loanUpdate));
    }

    @Operation(summary = "Request for loan approval", tags = { "Loan-Management", "post" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @PostMapping(value = "/request-approval/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> confirmApproval(@PathVariable UUID loanId, @RequestBody LoanDto loanDetails){
        return ResponseEntity.ok(loanService.requestLoanApproval(loanId, loanDetails));
    }

    @Operation(summary = "Update loan", tags = { "Loan-Management", "put" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @PutMapping(value = "/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> update(@PathVariable UUID loanId, @RequestBody LoanDto loanUpdate){
        return ResponseEntity.ok(loanService.updateLoan(loanId, loanUpdate));
    }
    @Operation(summary = "Delete loan by ID", description = "Deletes a loan with the specified ID", tags = { "Loan-Management", "delete" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Loan deleted successfully", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "404", description = "Loan not found", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "500", description = "Internal server error", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @DeleteMapping(value = "/{loanId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Object>> deleteLoan(@PathVariable("loanId") UUID loanId) {
        try {
            return new ResponseEntity<>(loanService.deleteLoan(loanId), HttpStatus.OK);
        } catch (NotFoundException e) {
            return new ResponseEntity<>(new ResponseBodyWrapperDto<>(createStatusResponse(),new NotFoundException("Loan with loan id: "+loanId+" not found")), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            return new ResponseEntity<>(new ResponseBodyWrapperDto<>(createStatusResponse(), new InternalErrorException("An error occurred while deleting the loan")), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
    @Operation(summary = "Filter loans", description = "Filter loans based on loan details", tags = { "Loan-Management", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<List<LoanDto>> filterLoans(@RequestBody LoanDto loanDetails) {
        return loanService.filterLoans(loanDetails.getLoanId(), loanDetails.getProductId());
    }

    @Operation(summary = "Get loan drafts by creator", description = "Get loan drafts created by a specific user", tags = { "Loan-Management", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/save-draft", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<List<LoanDto>> getLoanDraftsByCreator(@RequestBody LoanDto loanDetail) {
        return loanService.findLoanDraftByUserId(loanDetail);
    }
    @Operation(summary = "Get all loans", description = "Retrieve a paginated list of all loans", tags = { "Loan-Management", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanDto>> getAllLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(loanService.getAllLoans(pageable)).getBody();
    }
    @Operation(summary = "Get all pending loans", description = "Retrieve a paginated list of all pending loans", tags = { "Loan-Management", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/all/pending-loans", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanDto>> getAllPendingLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(loanService.listAllPendingLoans(pageable)).getBody();
    }

    @Operation(summary = "Generate repayment schedule", description = "Generate repayment schedule for the loan with the specified ID", tags = { "Loan-Management", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) })
    })
    @GetMapping(value = "generate_schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentSchedule(@PathVariable("loanId") UUID loanId){

        Map<String, Object> response = new HashMap<String, Object>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId));

        return ResponseEntity.ok(response);
    }

    private ResponseStatusDto createStatusResponse() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusDesc("An error occurred");
        statusDto.setStatusCode("1");
        return statusDto;
    }
}
