package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/loans")
//@Api(tags = "Loan Booking API")
public class LoanController {
    private final LoanService loanService;

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }
    @Autowired
    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Create Loan", notes = "This endpoint creates a loan.")
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> create(@RequestBody LoanDto loan){
        return ResponseEntity.ok(loanService.createLoan(loan));
    }

    @PostMapping(value = "/approve/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Loan", notes = "This endpoint approves a loan of a given loan Id.")
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> approve(@PathVariable UUID loanId, @RequestBody LoanDto loanUpdate){
        return ResponseEntity.ok(loanService.approveLoan(loanId, loanUpdate));
    }

    @PutMapping(value = "/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Loan", notes = "This endpoint retrieves a loan of a given loan Id.")
    public ResponseEntity<ResponseBodyWrapperDto<LoanDto>> update(@PathVariable String loanId, @RequestBody LoanDto loanUpdate){
        return ResponseEntity.ok(loanService.updateLoan(loanId, loanUpdate));
    }

    @DeleteMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Delete Loan", notes = "This endpoint deletes a loan of a given loan Id.")
    public ResponseEntity<String> deleteLoan(@Param("loanId") String loanId) {
        try {
            loanService.deleteLoan(loanId);
            return new ResponseEntity<>("Loan deleted successfully", HttpStatus.OK);
        } catch (NotFoundException e) {
            return new ResponseEntity<>("Loan not found", HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            e.printStackTrace();
            return new ResponseEntity<>("An error occurred while deleting the loan", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Loan", notes = "This endpoint retrieves loans of given loan id or loan name.")
    public List<LoanDto> filterLoans(@RequestParam(required = false) UUID loanId, @RequestParam(required = false) @RequestBody ProductDto product) {
        return loanService.filterLoans(loanId, product);
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Loan", notes = "This endpoint retrieves all loans.")
    public ResponseBodyWrapperDto<Page<LoanDto>> getAllLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(loanService.getAllLoans(pageable)).getBody();
    }

}
