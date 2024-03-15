package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.dto.SystemEventsAuditDto;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Audit Events", description = "Loan Audit Events APIs")
@RestController
@RequestMapping("/api/v1/events")
public class SystemEventsAuditController {
    private final SystemEventsAuditService systemEventsAuditService;

    @Autowired
    public SystemEventsAuditController(SystemEventsAuditService systemEventsAuditService) {
        this.systemEventsAuditService = systemEventsAuditService;
    }

    @Operation(summary = "Filter events", description = "Filter events based on loan ID", tags = { "events"})
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = SystemEventsAuditDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<SystemEventsAuditDto> filterEvents(@RequestParam(name = "loanId") UUID loanId,
                                                   @RequestHeader(value = "accessToken") String token,
                                                   @RequestParam("userId") UUID userId,
                                                   @RequestParam("username") String username) {

        if (isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return systemEventsAuditService.filterLoansEvents(loanId,populateUserDetails(userId,username,null));
    }

    @Operation(summary = "Get all events", description = "Retrieve a paginated list of all events", tags = { "events" })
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

        if (isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(systemEventsAuditService.getAllEvents(pageable, populateUserDetails(userId,username,null)));
    }

    private RequestBodyWrapperDto populateUserDetails(UUID id, String username, UUID loanId){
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

    private boolean isTokenInvalid(String token){
        //implement API call to validate token
        /*
        TokenValidatorResponse response = authTokenValidatorService.validateAuthToken(token);

        return response != null && "token_not_valid".equalsIgnoreCase(response.getCode());

         */
        return false;
    }
}
