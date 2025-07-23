package com.bazaratech.seabaas.controller;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.bazaratech.seabaas.dto.LoanInterestRateDto;
import com.bazaratech.seabaas.dto.request.RequestReviewDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleServiceV1;
import com.bazaratech.seabaas.util.ExcelProcessingUtil;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.dto.request.RepaymentScheduleRequestDto;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.multipart.MultipartFile;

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
    String token = "Token";


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Autowired
    public LoanScheduleController(
            LoanRepaymentScheduleService loanRepaymentScheduleService, LoanRepaymentScheduleServiceV1 loanRepaymentScheduleServiceV1,
            RetrieveUserDetailsService retrieveUserDetailsService, HttpServletRequest httpServletRequest) {
        this.loanRepaymentScheduleServiceV1 = loanRepaymentScheduleServiceV1;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.httpServletRequest = httpServletRequest;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;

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
        response.put("data", loanRepaymentScheduleServiceV1.generateLoanRepaymentSchedule(request, true, false, false, false));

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
     * Defines an endpoint to upload Excel file containing loanAccount and interestRate.
     *
     * This endpoint allows the client to Upload an Excel file and  the list of repayment schedules for a specific loans uploaded.
     * .
     *
     * @param file This is of type Multipart.
     *
     * @return A {@link ResponseEntity} containing a {@link Map<String,Object>} as the response body.
     **/
    @Operation(summary = "Upload Excel file", description = "Upload Excel file with columns loanAccount and interestRate and process the loan repayment schedule going forward")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/upload", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> processExcel(@RequestParam(name = "file") MultipartFile file) throws IOException {
        List<LoanInterestRateDto> result = loanRepaymentScheduleService.updateBulkLoanInterestRates(file);
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success, File is being processed");
        response.put("data", result);


        return ResponseEntity.ok(response);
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

        return ResponseEntity.ok(loanRepaymentScheduleService.updateSingleInterestRate(loanInterestRateDto));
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

        return ResponseEntity.ok(loanRepaymentScheduleService.reviewSingleInterestRate(requestReviewDto));
    }
}