package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.InstallmentFrequencyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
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

@Tag(name = "Installment-Frequency", description = "Installment Frequency APIs")
@RestController
@RequestMapping("/api/v1/loans/installment-frequency")
public class InstallmentFrequencyController {
    private final InstallmentFrequencyService installmentFrequencyService;

    public InstallmentFrequencyController(InstallmentFrequencyService installmentFrequencyService) {
        this.installmentFrequencyService = installmentFrequencyService;
    }
    @Operation(summary = "Get all installment frequencies", description = "Retrieve a list of all installment frequencies", tags = { "frequencies", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<InstallmentFrequencyDto>>> getAllFrequencies(){

            return ResponseEntity.ok(installmentFrequencyService.getAllFrequencies());
    }
}
