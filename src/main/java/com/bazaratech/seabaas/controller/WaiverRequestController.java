package com.bazaratech.seabaas.controller;


import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.WaiverRequestResponseDto;
import com.bazaratech.seabaas.services.WaiverRequestService;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * Defines APIs for waivers
 */
@Tag(name = "waiver-request", description = "Waiver request APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/waiver-request")
@Validated
public class WaiverRequestController {

    private final WaiverRequestService waiverRequestService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

    @Autowired
    public WaiverRequestController(WaiverRequestService waiverRequestService, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.waiverRequestService = waiverRequestService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }


    /**
     * Defines and endpoint to fetch a waiver request by its unique request ID.
     * This endpoint allows clients to retrieve a waiver request's details based on the provided request ID.
     * The request may contain specific waiver-related information, such as the reason for the waiver,
     * the associated customer, and the requested waiver amount. This is useful for tracking or reviewing
     * individual waiver requests in the system.
     *
     * @param authorization The authorization token (e.g., Bearer token) required to authenticate the request.
     *                      This is typically sent in the request header.
     * @param requestId The unique identifier (UUID) of the waiver request to be retrieved.
     **/
    @Operation(summary = "fetch waiver request by request id", description = "fetch waiver request by request id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/by-request-id/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<WaiverRequestResponseDto>> fetchWaiverRequestByRequestId(@RequestHeader(value = "Authorization") String authorization,
                                                                                                          @PathVariable(value = "requestId") UUID requestId){

        return ResponseEntity.ok(waiverRequestService.fetchByRequestId(requestId));
    }
}
