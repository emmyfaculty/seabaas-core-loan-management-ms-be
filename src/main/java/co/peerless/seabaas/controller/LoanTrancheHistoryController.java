package co.peerless.seabaas.controller;

import co.peerless.seabaas.services.LoanTrancheHistoryService;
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

@Tag(name = "Loan Tranche History", description = "Loan Tranche History APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/tranche-history")
@Validated
public class LoanTrancheHistoryController {

    private final LoanTrancheHistoryService loanTrancheHistoryService;

    @Autowired
    public LoanTrancheHistoryController(LoanTrancheHistoryService loanTrancheHistoryService) {
        this.loanTrancheHistoryService = loanTrancheHistoryService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Operation(summary = "Fetch tranche history for loan request")
    @GetMapping(value = "/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getTrancheHistory(@PathVariable("requestId") UUID requestId) {
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanTrancheHistoryService.getLoanTrancheHistory(requestId));

        return ResponseEntity.ok(response);
    }
}
