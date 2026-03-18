package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.dto.LoanInterestRateDto;
import co.peerless.seabaas.dto.request.BulkRequestReviewDto;
import co.peerless.seabaas.dto.request.RepaymentScheduleRequestDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.BatchStatusResponse;
import co.peerless.seabaas.dto.response.BulkRequestReviewResponse;
import co.peerless.seabaas.dto.response.LoanInterestRateDtoV2;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
import co.peerless.seabaas.services.LoanRepaymentScheduleService;
import co.peerless.seabaas.services.LoanRepaymentScheduleServiceV1;
import co.peerless.seabaas.services.LoanUpdateService;
import co.peerless.seabaas.util.ExcelProcessingUtil;
import co.peerless.seabaas.util.annotations.ValidCsvFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.security.access.prepost.PreAuthorize;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Defines an API for Loan Schedule
 */
@Tag(name = "Loan-Schedule", description = "Loan Schedule and Liquidation APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loanSchedule")
@Validated
public class LoanScheduleController {

    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanRepaymentScheduleServiceV1 loanRepaymentScheduleServiceV1;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final HttpServletRequest httpServletRequest;
    private final LoanUpdateService loanUpdateService;
    String token = "Token";


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Autowired
    public LoanScheduleController(
            LoanRepaymentScheduleService loanRepaymentScheduleService, LoanRepaymentScheduleServiceV1 loanRepaymentScheduleServiceV1,
            RetrieveUserDetailsService retrieveUserDetailsService, HttpServletRequest httpServletRequest, LoanUpdateService loanUpdateService) {
        this.loanRepaymentScheduleServiceV1 = loanRepaymentScheduleServiceV1;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.httpServletRequest = httpServletRequest;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;

        this.loanUpdateService = loanUpdateService;
    }

    /**
     * Defines an endpoint to generate a repayment schedule for a loan with the specified loan ID.
     * This endpoint allows the client to generate a repayment schedule for a loan based on its unique loan ID. The client
     * can also specify optional query parameters to customize the schedule generation, such as whether it is a request and
     * the type of loan. The generated repayment schedule is returned as a map containing relevant details about the loan's
     * repayment structure, such as installment amounts, due dates, and loan term.
     *
     * @param loanId The unique identifier of the loan for which the repayment schedule is to be generated.
     * @param isRequest A flag to indicate whether this is a request (default value is `TRUE`).
     * @param loanType The type of loan (e.g., corporate, individual, etc.), passed as a query parameter.
     *
     * @return A {@link ResponseEntity} containing a {@link Map<String, Object>} as the response body.
     **/
    @Operation(summary = "Generate repayment schedule", description = "Generate repayment schedule for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "generate-schedule/V0/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentSchedule(@PathVariable("loanId") UUID loanId, @RequestParam( value = "isRequest", required = false, defaultValue = "TRUE") Boolean isRequest,
                                                                         @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){


        if (isRequest.equals("TRUE"))
            isRequest = true;

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, isRequest, false, false, false));

        return ResponseEntity.ok(response);
    }

    @GetMapping(value = "generate-schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentScheduleV1(@PathVariable("loanId") UUID loanId, @RequestParam( value = "isRequest", required = false, defaultValue = "TRUE") Boolean isRequest,
                                                                           @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){


        if (isRequest.equals("TRUE"))
            isRequest = true;

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleServiceV1.generateLoanRepaymentSchedule(loanId, isRequest, false, false, false));

        return ResponseEntity.ok(response);
    }


    /**
     * Defines an endpoint to generate a repayment schedule using loan terms.
     *
     * This endpoint allows the client to generate a repayment schedule for a loan by providing the loan terms
     * (e.g., loan amount, interest rate, term duration, repayment frequency, etc.) in the request body.
     *
     * @param request A {@link RepaymentScheduleRequestDto} containing the loan terms needed to generate the repayment
     *                schedule. This may include parameters such as the loan amount, interest rate, loan term,
     *                repayment frequency, and other terms.
     *
     * @return A {@link ResponseEntity} containing a {@link Map<String, Object>} as the response body. The map
     *         represents the repayment schedule, which may include installment amounts, due dates, interest rates,
     *         and other relevant loan repayment details.
     **/


    @Operation(summary = "Generate repayment schedule using loan terms", description = "Generate repayment schedule by passing loan terms")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "generate-schedule", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentScheduleUsingLoanTerms(@RequestBody RepaymentScheduleRequestDto request){

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleServiceV1.generateLoanRepaymentSchedule(request, true, true, false, true));
        return ResponseEntity.ok(response);
    }



    /**
     * Defines an endpoint to retrieve the repayment schedule list for a loan with the specified loan ID.
     *
     * This endpoint allows the client to retrieve the list of repayment schedules for a specific loan, identified by its
     * unique loan ID.
     *
     * @param loanId The unique identifier of the loan for which the repayment schedule list is to be retrieved.
     *
     * @return A {@link ResponseEntity} containing a {@link Map<String, Object>} as the response body.
     **/
    @Operation(summary = "Get repayment schedule list", description = "Retrieve the repayment schedule list for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "get-schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getRepaymentScheduleList(@PathVariable("loanId") UUID loanId,
                                                                        @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.getLoanRepaymentScheduleList(loanId));

        return ResponseEntity.ok(response);
    }

    /**
     * Defines an endpoint to upload CSV file containing loanAccount and interestRate.
     *
     * This endpoint allows the client to Upload a CSV file for validation of the interest rates and loan account before processing.
     * .
     *
     * @param file This is of type Multipart.
     *
     * @return A {@link ResponseEntity} containing a {@link Map<String,Object>} as the response body.
     **/
    @Operation(summary = "Upload CSV file", description = "Upload CSV file with columns loanAccount and interestRate and process the loan repayment schedule going forward")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @PostMapping(value = "/upload", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> processCsv(@Valid @ValidCsvFile @RequestParam(name = "file") MultipartFile file) throws IOException {
        String batchId = UUID.randomUUID().toString();
        List<LoanInterestRateDtoV2> parsedRows =
                ExcelProcessingUtil.convertCSVRows(file);
        loanUpdateService.processBulkLoanInterestRates(parsedRows, batchId);
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success, Batch processing started");
        response.put("data", batchId);

        return ResponseEntity.ok(response);
    }


    /**
     * Defines an endpoint to return the individual records and status of a bulk interest change request.
     *
     * This endpoint allows the user to input the batchId as a path parameter.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link LoanInterestUploadModel} as the response body.
     **/
    @GetMapping("/batch/{batchId}")
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanInterestUploadModel>>> fetchBatchRecord(
            @PathVariable String batchId,
            @RequestParam("page") @Parameter(name = "page", description = "page number", example = "1") final int page,
            @RequestParam("size") @Parameter(name = "size", description = "number of records to be displayed on a page", example = "10") final int size,
            @RequestParam("sortBy") @Parameter(name = "sortBy", description = "sort page by which field", example = "lm_status") final String sortBy,
            @RequestParam("sortOrder") @Parameter(name = "sortOrder", description = "order of sort", example = "ASC") final String sortOrder) {

        return ResponseEntity.ok(loanUpdateService.getBatchRecords(batchId, page, size, sortBy, sortOrder));
    }

    /**
     * Defines an endpoint to return the summary status of a bulk interest change request.
     *
     * This endpoint allows the user to input the batchId as a path parameter.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link BatchStatusResponse} as the response body.
     **/
    @GetMapping("/summary/{batchId}/status")
    public ResponseEntity<ResponseBodyWrapperDto<BatchStatusResponse>> getBatchStatus(
            @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.getBatchStatus(batchId));
    }

    /**
     * Defines an endpoint to update the interest rate of a loan using loanAccount and interestRate.
     *
     * This endpoint allows the user to input the loan and the new interest rate in the body.
     * .
     *
     * @param loanInterestRateDto is of type LoanInterestRateDto .
     *
     * @return A {@link ResponseEntity} containing a {@link LoanInterestRateDto} as the response body.
     **/
    @Operation(summary = "Single loan interest rate update", description = "Pass in a loanAccount and interestRate and update the loan repayment schedule going forward")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/single/interest-rate/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> processSingleLoanInterestRateRequest(@RequestBody LoanInterestRateDto loanInterestRateDto) {

        return ResponseEntity.ok(loanUpdateService.updateSingleInterestRate(loanInterestRateDto));
    }

    /**
     * Defines an endpoint to review interest rate change using requestReviewDto .
     *
     * This endpoint allows a maker to approve an interest rate change request
     * .
     *
     * @param requestReviewDto is of type LoanInterestRateDto .
     *
     * @return A {@link ResponseEntity} containing a {@link RequestReviewDto} as the response body.
     **/
    @Operation(summary = "Single loan interest rate update", description = "Receives the request of the loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/single/interest-rate/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> processSingleLoanInterestRateReview(@RequestBody RequestReviewDto requestReviewDto) {

        return ResponseEntity.ok(loanUpdateService.reviewSingleInterestRate(requestReviewDto));
    }


    /**
     * Defines an endpoint to review bulk interest rate change using bulkRequestReviewDto .
     *
     * This endpoint allows a checker to approve an interest rate change request
     * .
     *
     * @param bulkRequestReviewDto is of type BulkRequestReviewDto .
     *
     * @return A {@link ResponseEntity} containing a {@link BulkRequestReviewResponse} as the response body.
     **/
    @Operation(summary = "Bulk loan interest rate update", description = "Receives the request of the loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/bulk/interest-rate/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<BulkRequestReviewResponse>>> processBulkLoanInterestRateReview(@RequestBody BulkRequestReviewDto bulkRequestReviewDto) {

        return ResponseEntity.ok(loanUpdateService.reviewBulkInterestRate(bulkRequestReviewDto));
    }
}