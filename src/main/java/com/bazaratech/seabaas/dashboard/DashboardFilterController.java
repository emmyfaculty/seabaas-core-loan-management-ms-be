package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.client.AuthTokenValidatorService;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Dashboard Filter", description = "Loan Management API")
@RestController
@RequestMapping(value = "/api/v1/loans/dashboard-filter")
public class DashboardFilterController {
    private final DashboardFilterService dashboardFilterService;
    private final AuthTokenValidatorService authTokenValidatorService;

    public DashboardFilterController(DashboardFilterService dashboardFilterService, AuthTokenValidatorService authTokenValidatorService) {
        this.dashboardFilterService = dashboardFilterService;
        this.authTokenValidatorService = authTokenValidatorService;
    }

    @Operation(summary = "Get all loans approved by user", description = "Retrieve a list of all loans approved by the specified user", tags = { "dashboard" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/approved-by-me/{userId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanResponseBodyDto>>> getAllLoansApprovedByMe(@PathVariable("userId") UUID userId,
                                                                                                     @RequestHeader(value = "accessToken") String token,
                                                                                                     @RequestParam("username") String username){

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return ResponseEntity.ok(dashboardFilterService.getAllLoansApprovedByMe(userId, populateUserDetails(userId, username)));
    }

    @Operation(summary = "Get all loans approved by user", description = "Retrieve a list of all loans approved by the specified user", tags = { "dashboard" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/approved-system-wide",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoansApprovedSystemWide(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestParam("userId") UUID userId,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("username") String username) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable = Pageable.ofSize(size).withPage(page);
        return ResponseEntity.ok(dashboardFilterService.listAllApprovedLoans(pageable, populateUserDetails(userId, username)));
    }

    private RequestBodyWrapperDto populateUserDetails(UUID id, String username) {
        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
        PermissionDto permission = new PermissionDto();
        UserDto user = new UserDto();
        user.setId(id);
        user.setUsername(username);
        permission.setUser(user);
        request.setPermission(permission);
        return request;
    }
}
