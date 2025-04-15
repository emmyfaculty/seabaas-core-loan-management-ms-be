package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.request.RepaymentRequestDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.RepaymentDetailsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/")
@RequiredArgsConstructor
public class LoanRepaymentDetailsController {
    private final RepaymentDetailsService repaymentDetailsService;

    @PostMapping(value = "/repayment-details", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> loanRepaymentExternalCall(@Valid @RequestBody RepaymentRequestDto repaymentRequestDto) {
        return ResponseEntity.ok(repaymentDetailsService.processLoanRepayment(repaymentRequestDto));
    }
}
