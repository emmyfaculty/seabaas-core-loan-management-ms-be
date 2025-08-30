package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.LoanLiquidationRequestDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.duplicate.prevention.DuplicatePrevention;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.services.LoanLiquidationService;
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
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Defines APIs for Loan Liquidation
 */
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

    /**
     * Defines endpoint that handles the request for a full loan liquidation for a customer.
     * This endpoint allows a customer to initiate a full liquidation of their loan.
     * A successful request will return a response containing details of the liquidation request.
     *
     * @param loanLiquidationRequestDto The details of the loan liquidation request,
     *                                  including the customer information and loan details.
     *                                  The object must be validated before processing.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that holds a
     *         string message or status indicating the result of the liquidation request.
     **/
    @Operation(summary = "Request loan full liquidation", description = "Request loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "full-liquidation/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> requestFullLoanLiquidation(@RequestBody @Valid LoanLiquidationRequestDto loanLiquidationRequestDto){

        return ResponseEntity.ok(loanLiquidationService.requestFullLoanLiquidation(loanLiquidationRequestDto));
    }

    /**
     * Defines an endpoint that handle the request for a partial loan liquidation for a customer.
     * This endpoint allows a customer to request the partial liquidation of their loan.
     * The request should include details about the partial liquidation amount and the customer
     * information, and the system will process the request accordingly.
     * A successful request will return a response confirming the status of the liquidation request.
     *
     * @param loanLiquidationRequestDto The details of the partial loan liquidation request.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a
     *         string message or status indicating the outcome of the liquidation request.
     **/
    @Operation(summary = "Request partial loan liquidation", description = "Request to partially liquidate a customer's loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "partial-liquidation/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> requestLoanPartialLiquidation(@RequestBody @Valid LoanLiquidationRequestDto loanLiquidationRequestDto){


        return ResponseEntity.ok(loanLiquidationService.requestPartialLoanLiquidation(loanLiquidationRequestDto));
    }

    /**
     * Defines an endpoint that handles the review of a full loan liquidation request for a customer.
     * This endpoint allows the system to process and review a full loan liquidation request.
     * A successful review will return a confirmation response containing relevant information about the review status.
     *
     * @param requestReviewDto The details of the loan liquidation review request,
     *                         including information required to process the review, such as the request ID
     *                         review status and comment. The request body must be validated
     *                         before processing.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that holds a
     *         string message or status indicating the outcome of the review operation.
     **/
    @Operation(summary = "review loan full liquidation", description = "review loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @DuplicatePrevention
    @PostMapping(value = "full-liquidation/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> reviewFullLoanLiquidation(@RequestBody @Valid RequestReviewDto requestReviewDto){

        return ResponseEntity.ok(loanLiquidationService.reviewFullLoanLiquidation(requestReviewDto));
    }

    /**
     * Defines an endpoint that handles the review of a partial loan liquidation request for a customer.
     * This endpoint allows the system to process and review a partial loan liquidation request.
     * The request typically includes information necessary for reviewing the partial liquidation,such as the request ID
     * review status and comment.
     *
     * A successful review will return a confirmation response containing relevant information about the review status.
     *
     * @param requestReviewDto The details of the partial loan liquidation review request.
     *                         The request body must be validated before processing.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a
     *         string message or status indicating the outcome of the review operation.
     **/
    @Operation(summary = "review loan partial liquidation", description = "review loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @DuplicatePrevention
    @PostMapping(value = "partial-liquidation/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> reviewLoanPartialLiquidation(@RequestBody @Valid RequestReviewDto requestReviewDto){

        return ResponseEntity.ok(loanLiquidationService.reviewPartialLoanLiquidation(requestReviewDto));
    }

    /**
     * Defines an endpoint that fetches all loan liquidation requests.
     * This endpoint retrieves a paginated list of all loan liquidation requests, allowing for easy navigation through the data.
     * The list includes both full and partial loan liquidation requests and may be filtered or paginated as needed.
     *
     * A successful request returns a paginated list of loan liquidation requests, along with the total count and pagination information.
     *
     * @param page The page number to fetch (zero-based index). Defaults to 0 if not specified.
     * @param size The number of records per page. If not provided, the server will use the default value of 50.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps a {@link Page} of {@link LoanLiquidationModel}.
     **/
    @Operation(summary = "fetch all loan liquidation requests", description = "fetch all loan liquidation requests")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanLiquidationModel>>> fetchAllLoanLiquidationRequests(@RequestParam(value = "page",  defaultValue = "0") int page,
                                                                                                              @RequestParam(value = "size", defaultValue = "50") int size){

        return ResponseEntity.ok(loanLiquidationService.fetchAllLoanLiquidationRequest(page, size));
    }

    /**
     * Defines an endpoint fetches the details of a single loan liquidation by request ID.
     * This endpoint retrieves the details of a specific loan liquidation request identified by its unique request ID.
     * The request ID should correspond to an existing liquidation request in the system.
     * The details returned include all relevant information about the liquidation, such as the customer, loan, and liquidation status.
     * @param requestId The unique identifier (UUID) of the loan liquidation request to retrieve.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps a {@link LoanLiquidationModel}.
     **/
    @Operation(summary = "fetch single loan liquidation detail", description = "fetch loan liquidation by request id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanLiquidationModel>> fetchLoanLiquidation(@PathVariable UUID requestId){

        return ResponseEntity.ok(loanLiquidationService.fetchLiquidationByRequestId(requestId));
    }

    @Operation(summary = "fetch loan outstanding balances", description = "fetch loan outstanding balances")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/outstanding-balance/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanOutstandingBalanceDto>> fetchLoanOutstandingBalance(@PathVariable(value = "loanId") UUID loanId){

        return ResponseEntity.ok(loanLiquidationService.fetchLoanOutstandingBalance(loanId));
    }


}
