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

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> create(@RequestBody LoanDto loan){
        return ResponseEntity.ok(loanService.createLoan(loan));
    }

    @PostMapping(value = "/save-draft" ,consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> createLoanDraft(@RequestBody LoanDto loan){
        return ResponseEntity.ok(loanService.createLoanDraft(loan));
    }

    @PostMapping(value = "/confirm-approval/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> requestApproval(@PathVariable UUID loanId, @RequestBody LoanDto loanUpdate){
        return ResponseEntity.ok(loanService.approveLoan(loanId, loanUpdate));
    }

    @PostMapping(value = "/request-approval/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> confirmApproval(@PathVariable UUID loanId, @RequestBody LoanDto loanDetails){
        return ResponseEntity.ok(loanService.requestLoanApproval(loanId, loanDetails));
    }

    @PutMapping(value = "/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> update(@PathVariable UUID loanId, @RequestBody LoanDto loanUpdate){
        return ResponseEntity.ok(loanService.updateLoan(loanId, loanUpdate));
    }

    @DeleteMapping(value = "/{loanId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Object>> deleteLoan(@PathVariable("loanId") UUID loanId) {
        try {
            ;
            return new ResponseEntity<>(loanService.deleteLoan(loanId), HttpStatus.OK);
        } catch (NotFoundException e) {
            return new ResponseEntity<>(new ResponseBodyWrapperDto<>(createStatusResponse(),new NotFoundException("Loan with loan id: "+loanId+" not found")), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            return new ResponseEntity<>(new ResponseBodyWrapperDto<>(createStatusResponse(), new InternalErrorException("An error occurred while deleting the loan")), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private ResponseStatusDto createStatusResponse() {
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusDesc("An error occurred");
        statusDto.setStatusCode("1");
        return statusDto;
    }

    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<List<LoanDto>> filterLoans(@RequestBody LoanDto loanDetails) {
        return loanService.filterLoans(loanDetails.getLoanId(), loanDetails.getProductId());
    }

    @GetMapping(value = "/save-draft", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<List<LoanDto>> getLoanDraftsByCreator(@RequestBody LoanDto loanDetail) {
        return loanService.findLoanDraftByUserId(loanDetail);
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanDto>> getAllLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(loanService.getAllLoans(pageable)).getBody();
    }

    @GetMapping(value = "/all/pending-loans", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanDto>> getAllPendingLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(loanService.listAllPendingLoans(pageable)).getBody();
    }

    @GetMapping(value = "generate_schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentSchedule(@PathVariable("loanId") UUID loanId){

        Map<String, Object> response = new HashMap<String, Object>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId));

        return ResponseEntity.ok(response);
    }
}
