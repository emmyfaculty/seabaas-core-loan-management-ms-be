package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.InterestAccrualOptionsDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.InterestAccrualOptionsService;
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

@Tag(name = "Interest-Accrual-Options", description = "Interest Accrual Options APIs")
@RestController
@RequestMapping("/api/v1/loans/interest-accrual-options")
public class InterestAccrualOptionsController {
    private final InterestAccrualOptionsService interestAccrualOptionsService;

    public InterestAccrualOptionsController(InterestAccrualOptionsService interestAccrualOptionsService) {
        this.interestAccrualOptionsService = interestAccrualOptionsService;
    }

    @Operation(summary = "Get all interest accrual options", description = "Retrieve a list of all interest accrual options", tags = { "interest-accrual-options", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<InterestAccrualOptionsDto>>> getAllInterestAccrualOption(){

            return ResponseEntity.ok(interestAccrualOptionsService.getAllInterestAccrualOption());
    }
}
