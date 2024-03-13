package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Loan-Management", description = "Loan Management APIs")
@RestController
@RequestMapping("/api/v1/events")
public class SystemEventsAuditController {
    private final SystemEventsAuditService systemEventsAuditService;

    @Autowired
    public SystemEventsAuditController(SystemEventsAuditService systemEventsAuditService) {
        this.systemEventsAuditService = systemEventsAuditService;
    }

    @Operation(summary = "Create Event", description = "This endpoint creates an event", tags = { "events", "post" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = SystemEventsAuditDto.class)) })
    })
    @ResponseBody
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SystemEventsAuditDto> create(@RequestBody SystemEventsAuditDto event){
        return ResponseEntity.ok(systemEventsAuditService.createEvent(event));
    }
    @Operation(summary = "Filter events", description = "Filter events based on loan ID or product", tags = { "events", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = SystemEventsAuditDto.class)) })
    })
    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<SystemEventsAuditDto> filterLoans(@RequestParam(required = false) UUID loanId, @RequestParam(required = false) @RequestBody ProductDto product) {
        return systemEventsAuditService.filterLoansEvents(loanId);
    }

    @Operation(summary = "Get all events", description = "Retrieve a paginated list of all events", tags = { "events", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = SystemEventsAuditModel.class)) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public Page<SystemEventsAuditModel> getAllEvents(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(systemEventsAuditService.getAllEvents(pageable)).getBody();
    }

}
