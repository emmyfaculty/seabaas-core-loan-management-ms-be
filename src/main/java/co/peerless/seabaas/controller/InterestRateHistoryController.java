package co.peerless.seabaas.controller;

import co.peerless.seabaas.services.InterestRateHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Defines APis for interest rate history
 */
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

    /**
     * Define an endpoint for fetching the history of all interate rate applied to the specified loan id
     * @param loanId - The ID of the loan
     * @return - The history of all interest rate changes for the specified {@code loanId}
     */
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
