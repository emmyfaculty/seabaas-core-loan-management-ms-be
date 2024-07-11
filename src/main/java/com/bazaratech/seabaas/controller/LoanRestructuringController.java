package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.LoanCheckerRequestDto;
import com.bazaratech.seabaas.dto.request.LoanRestructureRequestDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.LoanRestructureHistoryResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.RestructuringLoanResponseDto;
import com.bazaratech.seabaas.services.LoanRestructuringService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Loan-Restructuring", description = "Loan Restructuring APIs")
@CrossOrigin(originPatterns = "${client.integrations.allowed-origins}")
@RestController
@RequestMapping("/api/v1/restructure-loan")
@Validated
public class LoanRestructuringController {

    private final LoanRestructuringService loanRestructuringService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final HttpServletRequest httpServletRequest;
    String token = "Token";


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Autowired
    public LoanRestructuringController(LoanRestructuringService loanRestructuringService,
                                       RetrieveUserDetailsService retrieveUserDetailsService, HttpServletRequest httpServletRequest) {
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.httpServletRequest = httpServletRequest;
        this.loanRestructuringService = loanRestructuringService;

    }

    @Operation(summary = "Request loan restructure", description = "Request loan restructure for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> requestLoanRestructuring(@RequestHeader("Authorization") String authorizationHeader,
                                                                                                @RequestBody @Valid LoanRestructureRequestDto loanRestructureRequestDto){

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanRestructuringService.requestLoanRestructuring(loanRestructureRequestDto, userProfile, token, httpServletRequest));
    }

    @Operation(summary = "fetch loan restructuring history by loan id", description = "fetch loan restructuring history by loan id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/by-loan-id/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> fetchLoanRestructuringHistoryByLoanId(@RequestHeader(value = "Authorization") String authorization,
                                                                                                                         @PathVariable(value = "loanId") UUID loanId){

        String token = retrieveToken(authorization);
        CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanRestructuringService.fetchLoanRestructuringByLoanId(loanId));
    }

    @Operation(summary = "fetch loan restructuring history by request id", description = "fetch loan restructuring history by request id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/by-request-id/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> fetchLoanRestructuringHistoryByRequestId(@RequestHeader(value = "Authorization") String authorization,
                                                                                                                         @PathVariable(value = "requestId") UUID requestId){

        String token = retrieveToken(authorization);
        CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanRestructuringService.fetchLoanRestructuringByRequestId(requestId));
    }

    @Operation(summary = "Retrieve loan to be restructured by loan ID", description = "Retrieve loan details to be restructured by loan ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/retrieve-loan/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<RestructuringLoanResponseDto> getLoanByLoanId(@PathVariable("loanId") UUID loanId,
                                                                                @RequestHeader("Authorization") String authorizationHeader,
                                                                                HttpServletRequest httpServletRequest) {
        token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return loanRestructuringService.retrieveLoanByLoanId(loanId, token, httpServletRequest,userProfile);
    }



    @Operation(summary = "review for restructured loan request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/confirm-action", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> confirmAction(@RequestHeader("Authorization") String authorizationHeader,
                                                                                     HttpServletRequest httpServletRequest,
                                                                                     @RequestBody LoanCheckerRequestDto request) {
        token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);


        return ResponseEntity.ok(loanRestructuringService.reviewLoanRestructuring(userProfile, request, token, httpServletRequest, false));
    }


    @Operation(summary = "Request for loan restructure approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/request-approval/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> requestApproval(@PathVariable UUID requestId, @RequestHeader("Authorization") String authorizationHeader
                                                                                        , HttpServletRequest httpServletRequest){
        token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanRestructuringService.requestLoanRestructureReview(requestId, token, httpServletRequest, userProfile));
    }


}
