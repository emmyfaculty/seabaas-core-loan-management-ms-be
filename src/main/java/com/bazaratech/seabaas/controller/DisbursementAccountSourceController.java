package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.DisbursementAccountSourceDto;
import com.bazaratech.seabaas.dto.DisbursementMethodDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.DisbursementAccountSourceService;
import com.bazaratech.seabaas.services.DisbursementMethodService;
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

@Tag(name = "Loan-Disbursement-Account-Source", description = "Loan Disbursement Account Source APIs")
@RestController
@RequestMapping("/api/v1/loans/disbursement-account-source")
public class DisbursementAccountSourceController {
    private final DisbursementAccountSourceService disbursementAccountSourceService;

    public DisbursementAccountSourceController(DisbursementAccountSourceService disbursementAccountSourceService) {
        this.disbursementAccountSourceService = disbursementAccountSourceService;
    }

    @Operation(summary = "Get all disbursement sources", description = "Retrieve a list of all disbursement sources", tags = { "disbursement-sources", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<DisbursementAccountSourceDto>>> getAllDisbursementSources(){

            return ResponseEntity.ok(disbursementAccountSourceService.getAllDisbursementSources());
    }
}
