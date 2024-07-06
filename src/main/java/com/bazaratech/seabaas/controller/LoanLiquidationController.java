package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.request.LoanLiquidationRequestDto;
import com.bazaratech.seabaas.dto.request.RequestReviewDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.model.LoanLiquidationModel;
import com.bazaratech.seabaas.services.LoanLiquidationService;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Loan-Liquidation", description = "Loan Liquidation APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loan-liquidation")
@Validated
public class LoanLiquidationController {

    private final LoanLiquidationService loanLiquidationService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final HttpServletRequest httpServletRequest;


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Autowired
    public LoanLiquidationController(LoanLiquidationService loanLiquidationService,
                                    RetrieveUserDetailsService retrieveUserDetailsService, HttpServletRequest httpServletRequest) {
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.httpServletRequest = httpServletRequest;
        this.loanLiquidationService = loanLiquidationService;

    }

    @Operation(summary = "Request loan full liquidation", description = "Request loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "full-liquidation/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> requestFullLoanLiquidation(@RequestHeader("Authorization") String authorizationHeader,
                                                                                     @RequestBody @Valid LoanLiquidationRequestDto loanLiquidationRequestDto){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(loanLiquidationService.requestFullLoanLiquidation(loanLiquidationRequestDto, userProfile, token, httpServletRequest));
    }


    @Operation(summary = "Request partial loan liquidation", description = "Request to partially liquidate a customer's loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "partial-liquidation/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> requestLoanPartialLiquidation(@RequestHeader("Authorization") String authorizationHeader,
                                                                                     @RequestBody @Valid LoanLiquidationRequestDto loanLiquidationRequestDto){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(loanLiquidationService.requestPartialLoanLiquidation(loanLiquidationRequestDto, userProfile, token, httpServletRequest));
    }


    @Operation(summary = "review loan full liquidation", description = "review loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "full-liquidation/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> reviewFullLoanLiquidation(@RequestHeader("Authorization") String authorizationHeader,
                                                                                     @RequestBody @Valid RequestReviewDto requestReviewDto){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanLiquidationService.reviewFullLoanLiquidation(requestReviewDto, userProfile, token,  httpServletRequest));
    }


    @Operation(summary = "review loan partial liquidation", description = "review loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "partial-liquidation/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> reviewLoanPartialLiquidation(@RequestHeader("Authorization") String authorizationHeader,
                                                                                    @RequestBody @Valid RequestReviewDto requestReviewDto){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanLiquidationService.reviewPartialLoanLiquidation(requestReviewDto, userProfile, token,  httpServletRequest));
    }

    @Operation(summary = "fetch all loan liquidation requests", description = "fetch all loan liquidation requests")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanLiquidationModel>>> fetchAllLoanLiquidationRequests(@RequestHeader("Authorization") String authorizationHeader,
                                                                                                              @RequestParam(value = "page",  defaultValue = "0") int page,
                                                                                                              @RequestParam(value = "size", defaultValue = "50") int size){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanLiquidationService.fetchAllLoanLiquidationRequest(page, size));
    }


    @Operation(summary = "fetch single loan liquidation detail", description = "fetch loan liquidation by request id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanLiquidationModel>> fetchLoanLiquidation(@RequestHeader("Authorization") String authorizationHeader,
                                                                                             @PathVariable UUID requestId){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanLiquidationService.fetchLiquidationByRequestId(requestId));
    }




    @Operation(summary = "fetch loan outstanding balances", description = "fetch loan outstanding balances")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/outstanding-balance/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanOutstandingBalanceDto>> fetchLoanOutstandingBalance(@RequestHeader("Authorization") String authorizationHeader,
                                                                                                        @PathVariable(value = "loanId") UUID loanId){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(loanLiquidationService.fetchLoanOutstandingBalance(loanId));
    }


}
