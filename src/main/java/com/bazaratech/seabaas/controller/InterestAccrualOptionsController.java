package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.InterestAccrualOptionsDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.InterestAccrualOptionsService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loans/interest-accrual-options")
public class InterestAccrualOptionsController {
    private final InterestAccrualOptionsService interestAccrualOptionsService;

    public InterestAccrualOptionsController(InterestAccrualOptionsService interestAccrualOptionsService) {
        this.interestAccrualOptionsService = interestAccrualOptionsService;
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Loan", notes = "This endpoint retrieves all loans.")
    public ResponseEntity<ResponseBodyWrapperDto<List<InterestAccrualOptionsDto>>> getAllInterestAccrualOption(){

            return ResponseEntity.ok(interestAccrualOptionsService.getAllInterestAccrualOption());
    }
}
