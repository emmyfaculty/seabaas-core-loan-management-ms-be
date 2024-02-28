package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.services.LoanService;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
//@Api(tags = "Events Audit API")
public class SystemEventsAuditController {
    private final SystemEventsAuditService systemEventsAuditService;

    @Autowired
    public SystemEventsAuditController(SystemEventsAuditService systemEventsAuditService) {
        this.systemEventsAuditService = systemEventsAuditService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Create Event", notes = "This endpoint creates an event.")
    @ResponseBody
    public ResponseEntity<SystemEventsAuditDto> create(@RequestBody SystemEventsAuditDto event){
        return ResponseEntity.ok(systemEventsAuditService.createEvent(event));
    }
    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Events", notes = "This endpoint retrieves events of given loan id.")
    public List<SystemEventsAuditDto> filterLoans(@RequestParam(required = false) UUID loanId, @RequestParam(required = false) @RequestBody ProductDto product) {
        return systemEventsAuditService.filterLoansEvents(loanId);
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    //@ApiOperation(value = "Get Events", notes = "This endpoint retrieves all loan events.")
    public Page<SystemEventsAuditModel> getAllEvents(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(systemEventsAuditService.getAllEvents(pageable)).getBody();
    }

}
