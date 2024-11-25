package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.InterestRateHistoryResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.model.lms.FloatingInterestDetailsModel;
import com.bazaratech.seabaas.services.FloatingInterestService;
import com.bazaratech.seabaas.services.InterestRateHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Tag(name = "Interest Rate", description = "Interest Rate History APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/interest-rate-history")
@Validated
public class InterestRateHistoryController {

    private final InterestRateHistoryService interestRateHistoryService;

    @Autowired
    public InterestRateHistoryController(InterestRateHistoryService interestRateHistoryService) {
        this.interestRateHistoryService = interestRateHistoryService;
    }
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Operation(summary = "Fetch interest rate history for loan")
    @GetMapping(value = "/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> create(@PathVariable("loanId") UUID loanId){

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", interestRateHistoryService.getLoanInterestRateHistory(loanId));

        return ResponseEntity.ok(response);
    }
}
