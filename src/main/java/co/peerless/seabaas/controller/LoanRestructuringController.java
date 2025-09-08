package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.dto.request.LoanCheckerRequestDto;
import co.peerless.seabaas.dto.request.LoanRestructureRequestDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDto;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.LoanRestructureHistoryResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.RestructuringLoanResponseDto;
import co.peerless.seabaas.duplicate.prevention.DuplicatePrevention;
import co.peerless.seabaas.services.LoanRestructuringService;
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
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Defines APIs for Loan Restructuring
 */
@Tag(name = "Loan-Restructuring", description = "Loan Restructuring APIs")
@CrossOrigin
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

    /**
     * Defines an endpoint to request a loan restructure for a customer.
     * This endpoint allows the client to initiate a loan restructuring request, which involves sending a loan restructure request
     * for a customer.
     *
     * @param loanRestructureRequestDto The loan restructure request details encapsulated in a DTO.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a {@link LoanResponseBodyDto} as the
     *         response body. The response contains details of the restructuring request result, including success or failure.
     **/
    @Operation(summary = "Request loan restructure", description = "Request loan restructure for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> requestLoanRestructuring(@RequestBody @Valid LoanRestructureRequestDto loanRestructureRequestDto){

        return ResponseEntity.ok(loanRestructuringService.requestLoanRestructuring(loanRestructureRequestDto));
    }

    /**
     * Defines an endpoint to fetch the loan restructuring history by loan ID.
     * This endpoint allows the client to retrieve the history of loan restructurings associated with a specific loan,
     * identified by the loan ID.
     *
     * @param loanId The unique identifier of the loan whose restructuring history is to be fetched.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a list of
     *         {@link LoanRestructureHistoryResponseDto}. The response body includes the loan restructuring history details
     *         for the specified loan, such as the date the reviewed was done and types of restructurings performed.
     **/
    @Operation(summary = "fetch loan restructuring history by loan id", description = "fetch loan restructuring history by loan id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/by-loan-id/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> fetchLoanRestructuringHistoryByLoanId(@PathVariable(value = "loanId") UUID loanId){

        return ResponseEntity.ok(loanRestructuringService.fetchLoanRestructuringByLoanId(loanId));
    }

    /**
     * Defines an endpoint to fetch the loan restructuring history by request ID.
     * This endpoint allows the client to retrieve the history of loan restructurings associated with a specific loan
     * restructuring request, identified by the request ID.
     *
     * @param requestId The unique identifier of the loan restructuring request whose history is to be fetched.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a list of
     *         {@link LoanRestructureHistoryResponseDto}. The response body includes the history details for the
     *         specified restructuring request, such as the dates and actions taken for that request.
     **/
    @Operation(summary = "fetch loan restructuring history by request id", description = "fetch loan restructuring history by request id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/by-request-id/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>>> fetchLoanRestructuringHistoryByRequestId(@PathVariable(value = "requestId") UUID requestId){

        return ResponseEntity.ok(loanRestructuringService.fetchLoanRestructuringByRequestId(requestId));
    }

    /**
     * Defines an endpoint to retrieve the loan details to be restructured by loan ID.
     * This endpoint allows the client to retrieve the details of a loan that is eligible for restructuring,
     * identified by its loan ID.
     * @param loanId The unique identifier of the loan to be retrieved. This ID is passed as a path variable in the URL.
     *
     * @return A {@link ResponseBodyWrapperDto} containing a {@link RestructuringLoanResponseDto} that includes the
     *         details of the loan to be restructured, such as loan amount, term, customer details, and other relevant
     *         loan attributes.
     **/
    @Operation(summary = "Retrieve loan to be restructured by loan ID", description = "Retrieve loan details to be restructured by loan ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/retrieve-loan/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<RestructuringLoanResponseDto> getLoanByLoanId(@PathVariable("loanId") UUID loanId) {

        return loanRestructuringService.retrieveLoanByLoanId(loanId);
    }

    /**
     * Defines an endpoint to review and confirm actions for a restructured loan request.
     * This endpoint allows the client to review and confirm an action for a loan restructuring request.
     *
     * @param request The details of the loan restructuring request, encapsulated in a {@link LoanCheckerRequestDto}.
     *                This includes the relevant information for reviewing and confirming the action for the loan restructuring.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a {@link LoanResponseBodyDto}
     *         as the response body.
     **/
    @Operation(summary = "review for restructured loan request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
//    @DuplicatePrevention
    @PostMapping(value = "/confirm-action", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> confirmAction(@RequestBody LoanCheckerRequestDto request) {

        return ResponseEntity.ok(loanRestructuringService.reviewLoanRestructuring(request, false));
    }


    @Operation(summary = "Request for loan restructure approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/request-approval/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> requestApproval(@PathVariable UUID requestId){

        return ResponseEntity.ok(loanRestructuringService.requestLoanRestructureReview(requestId));
    }


}
