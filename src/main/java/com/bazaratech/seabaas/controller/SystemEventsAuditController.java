package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.services.SystemEventsAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "System Audit Events", description = "Loan Audit Events APIs")
@RestController
@RequestMapping("/api/v1/events")
public class SystemEventsAuditController {
    private final SystemEventsAuditService systemEventsAuditService;
    private final AuthTokenValidatorService authTokenValidatorService;
    private final HttpServletRequest httpServletRequest;

    @Autowired
    public SystemEventsAuditController(SystemEventsAuditService systemEventsAuditService, AuthTokenValidatorService authTokenValidatorService, HttpServletRequest httpServletRequest) {
        this.systemEventsAuditService = systemEventsAuditService;
        this.authTokenValidatorService = authTokenValidatorService;
        this.httpServletRequest = httpServletRequest;
    }

    @Operation(summary = "Filter events", description = "Filter events based on loan ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = SystemEventsAuditModel.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<SystemEventsAuditModel> filterEvents(@RequestParam(name = "loanId") UUID loanId,
                                                   @RequestHeader(value = "accessToken") String token,
                                                   @RequestParam("userId") UUID userId,
                                                   @RequestParam("username") String username) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return systemEventsAuditService.filterLoansEvents(loanId,populateUserDetails(userId,username),httpServletRequest);
    }

    @Operation(summary = "Get all events", description = "Retrieve a paginated list of all events")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = SystemEventsAuditModel.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<SystemEventsAuditModel>> getAllEvents(
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        return ResponseEntity.ok(systemEventsAuditService.getAllEvents(pageable, populateUserDetails(userId,username),httpServletRequest));
    }

    private RequestBodyWrapperDto populateUserDetails(UUID id, String username){
        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
        PermissionDto permission = new PermissionDto();
        UserDto user = new UserDto();
        LoanDto loan = new LoanDto();
        user.setId(id);
        user.setUsername(username);
        permission.setUser(user);
        request.setLoan(loan);
        request.setPermission(permission);
        return request;
    }
}
