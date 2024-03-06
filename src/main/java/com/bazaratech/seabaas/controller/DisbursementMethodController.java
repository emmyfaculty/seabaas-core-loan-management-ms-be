package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.DisbursementMethodDto;
import com.bazaratech.seabaas.dto.InstallmentFrequencyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.DisbursementMethodService;
import com.bazaratech.seabaas.services.InstallmentFrequencyService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loans/disbursement-method")
public class DisbursementMethodController {
    private final DisbursementMethodService disbursementMethodService;

    public DisbursementMethodController(DisbursementMethodService disbursementMethodService) {
        this.disbursementMethodService = disbursementMethodService;
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Loan", notes = "This endpoint retrieves all loans.")
    public ResponseEntity<ResponseBodyWrapperDto<List<DisbursementMethodDto>>> getAllDisbursementMethods(){

            return ResponseEntity.ok(disbursementMethodService.getAllDisbursementMethods());
    }
}
