package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.request.ChargeRequestDto;
import com.bazaratech.seabaas.dto.request.ChargeRequestDtoWrapper;
import com.bazaratech.seabaas.dto.response.ChargeResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.ChargeService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

import static com.bazaratech.seabaas.constants.Constants.AUTHORIZATION_HEADER_TEXT;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Charges", description = "Loan Management Charges APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/charges")
public class ChargeController {

    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final ChargeService chargeService;
    private final HttpServletRequest httpServletRequest;
    UserProfileDto userProfile = new UserProfileDto();
    String token = "Token";

    @Autowired
    public ChargeController(final ChargeService chargeService, final HttpServletRequest httpServletRequest,
                            final RetrieveUserDetailsService retrieveUserDetailsService) {
        this.chargeService = chargeService;
        this.httpServletRequest = httpServletRequest;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @Operation(summary = "Create new charges in bulk by loanId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeRequestDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @PostMapping(value = "/{loanId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ChargeResponseDto>> createChargesInBulkByLoanId(@RequestHeader(AUTHORIZATION_HEADER_TEXT) String authorizationHeader,
                                                                 @PathVariable(value = "loanId", required = true) UUID loanId,
                                                                 @RequestParam(value = "isRequest", required = true) Boolean isRequest,
                                                                 @RequestBody ChargeRequestDtoWrapper chargeRequestDtoWrapper) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(chargeService.createChargesInBulkByLoanId(chargeRequestDtoWrapper.getCharges(), userProfile, loanId, isRequest));
    }

    @Operation(summary = "Get Charge by chargeId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeResponseDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @GetMapping(value = "/{chargeId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<ChargeResponseDto>> getChargeByChargeId(@RequestHeader(AUTHORIZATION_HEADER_TEXT) String authorizationHeader,
                                                                                         @PathVariable(value = "chargeId", required = true) UUID chargeId) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(chargeService.getChargeByChargeId(chargeId));
    }

    @Operation(summary = "Get All charges by LoanId or RequestId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeResponseDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @GetMapping(value = "/{loanId}/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<ChargeResponseDto>>> getAllChargesByLoanIdOrRequestId(@RequestHeader(AUTHORIZATION_HEADER_TEXT) String authorizationHeader,
                                                                                                            @PathVariable(value = "loanId", required = true) UUID loanId,
                                                                                                            @RequestParam(value = "isRequest", required = true) Boolean isRequest) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(chargeService.getAllChargesByLoanIdOrRequestId(loanId, isRequest));
    }

    @Operation(summary = "Update charge by chargeId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeRequestDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @PatchMapping(value = "/{chargeId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<ChargeResponseDto>> updateCharge(@RequestHeader(AUTHORIZATION_HEADER_TEXT) String authorizationHeader,
                                                                                  @PathVariable(value = "chargeId", required = true) UUID chargeId,
                                                                                  @RequestBody @Valid ChargeRequestDto chargeRequestDto) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(chargeService.updateChargeByChargeId(chargeId, chargeRequestDto, userProfile));
    }

    @Operation(summary = "Update charges in bulk by loanId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeRequestDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @PatchMapping(value = "/{loanId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ChargeResponseDto>> updateChargesInBulk(@RequestHeader(AUTHORIZATION_HEADER_TEXT) String authorizationHeader,
                                                                                         @PathVariable(value = "loanId", required = true) UUID loanId,
                                                                                         @RequestParam(value = "isRequest", required = true) Boolean isRequest,
                                                                                         @RequestBody @Valid ChargeRequestDtoWrapper chargeRequestDtoWrapper) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(chargeService.updateChargesInBulkByLoanId(chargeRequestDtoWrapper.getCharges(), userProfile, loanId, isRequest));
    }

    @Operation(summary = "Delete charge by chargeId")
    @ApiResponses({
            @ApiResponse(responseCode = "204", content = {
                    @Content(schema = @Schema(), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @DeleteMapping(value = "/{chargeId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto> deleteChargeByChargeId(@RequestHeader(AUTHORIZATION_HEADER_TEXT) String authorizationHeader,
                                                                         @PathVariable(value = "chargeId", required = true) final UUID chargeId) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        chargeService.deleteChargeByChargeId(chargeId);
        return ResponseEntity.noContent().build();
    }
}
