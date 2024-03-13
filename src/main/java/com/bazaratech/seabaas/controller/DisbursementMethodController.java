package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.DisbursementMethodDto;
import com.bazaratech.seabaas.dto.InstallmentFrequencyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.DisbursementMethodService;
import com.bazaratech.seabaas.services.InstallmentFrequencyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Loan-Disbursement-Methods", description = "Loan Disbursement Methods APIs")
@RestController
@RequestMapping("/api/v1/loans/disbursement-method")
public class DisbursementMethodController {
    private final DisbursementMethodService disbursementMethodService;

    public DisbursementMethodController(DisbursementMethodService disbursementMethodService) {
        this.disbursementMethodService = disbursementMethodService;
    }

    @Operation(summary = "Get all disbursement methods", description = "Retrieve a list of all disbursement methods", tags = { "disbursement-methods", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<DisbursementMethodDto>>> getAllDisbursementMethods(){

            return ResponseEntity.ok(disbursementMethodService.getAllDisbursementMethods());
    }
}
