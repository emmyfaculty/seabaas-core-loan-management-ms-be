package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.request.ChargeRequestDto;
import co.peerless.seabaas.dto.request.ChargeRequestDtoWrapper;
import co.peerless.seabaas.dto.response.ChargeResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.services.ChargeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Defines the Charges APIs
 */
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

    /**
     * Defines the endpoint for applying multiple charges to a loan.
     *
     * @param loanId - The ID of either a loan request or a loan.
     * @param isRequest - True if the {@code loanId} refers to a loan request; false if it refers to a loan.
     * @param chargeRequestDtoWrapper - The charge payload containing the charges to be applied.
     * @return A list of applied charges.
     */
    @Operation(summary = "Create new charges in bulk by loanId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeRequestDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @Deprecated
    @PostMapping(value = "/{loanId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ChargeResponseDto>> createChargesInBulkByLoanId(@PathVariable(value = "loanId", required = true) UUID loanId,
                                                                               @RequestParam(value = "isRequest", required = true) Boolean isRequest,
                                                                               @RequestBody ChargeRequestDtoWrapper chargeRequestDtoWrapper) {
        return ResponseEntity.ok(chargeService.createChargesInBulkByLoanId(chargeRequestDtoWrapper.getCharges(), loanId, isRequest, AccountEventEnum.Disbursement));
    }

    /**
     * Defines endpoint for retrieving a charge based on the specified charge ID.
     *
     * @param chargeId - The ID of the charge to be fetched.
     * @return - The charge associated with the given charge ID, or null if no charge is found.
     */
    @Operation(summary = "Get Charge by chargeId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeResponseDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @GetMapping(value = "/{chargeId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<ChargeResponseDto>> getChargeByChargeId(@PathVariable(value = "chargeId", required = true) UUID chargeId) {
        return ResponseEntity.ok(chargeService.getChargeByChargeId(chargeId));
    }

    /**
     * Defines endpoint for retrieving all charge based on the specified loan ID.
     *
     * @param loanId - The ID of the loan
     * @return - The charge associated with the given loan ID, or null if no charge is found.
     */
    @Operation(summary = "Get All charges by LoanId or RequestId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeResponseDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @GetMapping(value = "/{loanId}/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<ChargeResponseDto>>> getAllChargesByLoanIdOrRequestId(@PathVariable(value = "loanId", required = true) UUID loanId) {
        ResponseBodyWrapperDto<List<ChargeResponseDto>> responseBodyWrapperDto = new ResponseBodyWrapperDto<>(
                ResponseStatusDto.builder()
                        .statusCode(String.valueOf(HttpStatus.OK.value()))
                        .statusDesc("Charges fetched successfully")
                        .build(),
                chargeService.getAllChargesByLoanIdOrRequestId(loanId)
        );
        return ResponseEntity.ok(responseBodyWrapperDto);
    }

    /**
     * Defines endpoint for updating charge based on the specified charge ID.
     *
     * @param chargeId - The ID of the charge
     * @param chargeRequestDto - - The charge payload containing the charges to be updated.
     * @return The charge associated with the given loan ID, or null if no charge is found.
     */
    @Operation(summary = "Update charge by chargeId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeRequestDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @PatchMapping(value = "/{chargeId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<ChargeResponseDto>> updateCharge(@PathVariable(value = "chargeId", required = true) UUID chargeId,
                                                                                  @RequestBody @Valid ChargeRequestDto chargeRequestDto) {

        return ResponseEntity.ok(chargeService.updateChargeByChargeId(chargeId, chargeRequestDto, chargeRequestDto.getAccountingEventType()));
    }

    /**
     * Defines endpoint for updating charges in bulk based on the specified loan ID.
     * @param loanId - The ID of the loan whose charges are to be updated
     * @param isRequest - True if the {@code loanId} refers to a loan request; false if it refers to a loan.
     * @param chargeRequestDtoWrapper The charge payload containing the charges to be applied.
     * @param accountEventEnum - The accounting Event in which this charge is applicable
     * @return - A list of updated charges.
     */
    @Operation(summary = "Update charges in bulk by loanId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = ChargeRequestDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @PatchMapping(value = "/{loanId}/bulk", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ChargeResponseDto>> updateChargesInBulk(@PathVariable(value = "loanId", required = true) UUID loanId,
                                                                       @RequestParam(value = "isRequest", required = true) Boolean isRequest,
                                                                       @RequestBody @Valid ChargeRequestDtoWrapper chargeRequestDtoWrapper,
                                                                       @RequestParam(value = "accountEventType", required = true) AccountEventEnum accountEventEnum) {

        return ResponseEntity.ok(chargeService.updateChargesInBulkByLoanId(chargeRequestDtoWrapper.getCharges(), loanId, isRequest, accountEventEnum));
    }

    /**
     * Defines endpoint for deleting a charge based on the specified charge ID.
     * @param chargeId - The ID of the charge to be deleted
     * @return;
     */
    @Operation(summary = "Delete charge by chargeId")
    @ApiResponses({
            @ApiResponse(responseCode = "204", content = {
                    @Content(schema = @Schema(), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "500", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "400", content = {@Content(schema = @Schema())}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = {@Content(schema = @Schema())})
    })
    @DeleteMapping(value = "/{chargeId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto> deleteChargeByChargeId(@PathVariable(value = "chargeId", required = true) final UUID chargeId) {

        chargeService.deleteChargeByChargeId(chargeId);
        return ResponseEntity.noContent().build();
    }
}
