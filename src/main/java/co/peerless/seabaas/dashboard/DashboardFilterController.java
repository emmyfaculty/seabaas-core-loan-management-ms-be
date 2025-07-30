package co.peerless.seabaas.dashboard;

import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.RecordDashboardSummaryDto;
import co.peerless.seabaas.dto.response.RequestDashboardSummaryDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.ApprovalByEnum;
import co.peerless.seabaas.enums.InitiatedByEnum;
import co.peerless.seabaas.enums.LoanFilterRecordStatus;
import co.peerless.seabaas.enums.LoanFilterRequestStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.RecordsBranchEnum;
import co.peerless.seabaas.enums.RequestsBranchEnum;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static co.peerless.seabaas.util.CommonUtil.isCorporateLoan;
import static co.peerless.seabaas.util.CommonUtil.isOverdraftLoan;

/**
 * REST Controller responsible for handling API requests related to the "Dashboard Filter" in the context of loan management.
 * <p>
 * This controller exposes RESTFul endpoints for filtering and retrieving data related to corporate loans.
 * It is specifically designed for the loan management dashboard, where users can apply various filters
 * to display relevant loan data based on specific criteria such as loan type, status, or other business parameters.
 * </p>
 **/
 @Tag(name = "Dashboard Filter", description = "Loan Management API")
@RestController
@CrossOrigin
@RequestMapping(value = "/api/v1/loans/dashboard-filter")
@Validated
public class DashboardFilterController {
    private final DashboardFilterService dashboardFilterService;
    private final CorporateDashboardFilterService corporateDashboardFilterService;
    private final OverdraftDashboardFilterService overdraftDashboardFilterService;
    String token = "Token";

    public DashboardFilterController(DashboardFilterService dashboardFilterService, CorporateDashboardFilterService corporateDashboardFilterService, OverdraftDashboardFilterService overdraftDashboardFilterService) {
        this.dashboardFilterService = dashboardFilterService;
        this.corporateDashboardFilterService = corporateDashboardFilterService;
        this.overdraftDashboardFilterService = overdraftDashboardFilterService;
    }

    @Operation(summary = "Get all loan requests", description = "Retrieve a paginated list of all loan requests")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> loanRequestFilters(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            @RequestParam(name = "loanStatus", required = false) List<LoanFilterRequestStatus> loanStatus,
            @RequestParam(name = "reviewers", required = false) String reviewers,
            @RequestParam(name = "branch", required = false) RequestsBranchEnum branch,
            @RequestParam(name = "sentTo", required = false) ApprovalByEnum sentTo,
            @RequestParam(name = "initiatedBy", required = false) InitiatedByEnum initiatedBy,
            @RequestParam(value = "fromDate", required = false) String startDate,
            @RequestParam(value = "toDate", required = false) String endDate,
            @RequestParam(name = "search", required = false) String acctNo) {

        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateDashboardFilterService.getAllLoanRequestsWithFilters(loanStatus, reviewers, branch, sentTo, initiatedBy,startDate,endDate
                    , acctNo, CommonUtil.pageable(page, size)));
        else if (isOverdraftLoan(loanType))
            return ResponseEntity.ok(overdraftDashboardFilterService.getAllLoanRequestsWithFilters(loanStatus, reviewers, branch, sentTo, initiatedBy,startDate,endDate
                   , acctNo, CommonUtil.pageable(page, size)));
        return ResponseEntity.ok(dashboardFilterService.getAllLoanRequestsWithFilters(loanStatus, reviewers, branch, sentTo, initiatedBy,startDate,endDate
                , acctNo, CommonUtil.pageable(page, size)));

    }

    @Operation(summary = "Get all loan records", description = "Retrieve a paginated list of all loan records")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/records", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> loanRecordFilters(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            @RequestParam(name = "loanStatus", required = false) List<LoanFilterRecordStatus> loanStatus,
            @RequestParam(name = "productIds", required = false) List<String> productIds,
            @RequestParam(name = "branch", required = false) RecordsBranchEnum branch,
            @RequestParam(name = "approvedBy", required = false) ApprovalByEnum approvedBy,
            @RequestParam(name = "createdBy", required = false) InitiatedByEnum createdBy,
            @RequestParam(value = "fromDate", required = false) String startDate,
            @RequestParam(value = "toDate", required = false) String endDate,
            @RequestParam(name = "search", required = false) String acctOrLoanAcctNo
            ) {

        if (isCorporateLoan(loanType)) {
            return ResponseEntity.ok(corporateDashboardFilterService.getAllLoansRecordsWithFilters(loanStatus, productIds, branch, approvedBy, createdBy, startDate, endDate
                    , acctOrLoanAcctNo, CommonUtil.pageable(page, size)));
        } else if (isOverdraftLoan(loanType)) {
            return ResponseEntity.ok(overdraftDashboardFilterService.getAllLoansRecordsWithFilters(loanStatus, productIds, branch, approvedBy, createdBy,startDate,endDate
                    , acctOrLoanAcctNo, CommonUtil.pageable(page, size)));
        } else {
            return ResponseEntity.ok(dashboardFilterService.getAllLoansRecordsWithFilters(loanStatus, productIds, branch, approvedBy, createdBy, startDate, endDate
                    , acctOrLoanAcctNo, CommonUtil.pageable(page, size)));
        }

    }

    @Operation(summary = "Get all loan request application stage summary", description = "Retrieve the summary of loan request application stage")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "request/summary", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<RequestDashboardSummaryDto>> fetchRequestDashboardSummary(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                                           @RequestParam(name = "sentTo", required = false) ApprovalByEnum sentTo,
                                                                                                           @RequestParam(name = "initiatedBy", required = false) InitiatedByEnum initiatedBy,
                                                                                                           @RequestParam(name = "branch", required = false) RequestsBranchEnum branch) {
        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateDashboardFilterService.getRequestDashboardSummary(sentTo, initiatedBy, branch));
        else if (isOverdraftLoan(loanType))
            return ResponseEntity.ok(overdraftDashboardFilterService.getRequestDashboardSummary(sentTo, initiatedBy, branch));
        return ResponseEntity.ok(dashboardFilterService.getRequestDashboardSummary(sentTo, initiatedBy, branch));

    }

    @Operation(summary = "Get all loan records application stage summary", description = "Retrieve the summary of loan records application stage")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "record/summary", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<RecordDashboardSummaryDto>> fetchRecordDashboardSummary(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                                         @RequestParam(name = "sentTo", required = false) ApprovalByEnum sentTo,
                                                                                                         @RequestParam(name = "initiatedBy", required = false) InitiatedByEnum initiatedBy,
                                                                                                         @RequestParam(name = "branch", required = false) RecordsBranchEnum branch) {
        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateDashboardFilterService.getRecordDashboardSummary(sentTo, initiatedBy, branch));
        else if (isOverdraftLoan(loanType))
            return ResponseEntity.ok(overdraftDashboardFilterService.getRecordDashboardSummary(sentTo, initiatedBy, branch));
        return ResponseEntity.ok(dashboardFilterService.getRecordDashboardSummary(sentTo, initiatedBy, branch));

    }

    @Operation(summary = "Get all loans updated within a specified date range")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "400", description = "Bad request", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests/updated-on", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansByLastUpdatedOn(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                        @RequestParam("fromDate") String startDate,
                                                                                        @RequestParam("toDate") String endDate,
                                                                                        @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                        @RequestParam(name = "size", defaultValue = "50") int size) {

        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateDashboardFilterService.getAllLoansByLastUpdatedOn(startDate, endDate,CommonUtil.pageable(page, size)
            )).getBody();
        else if (isOverdraftLoan(loanType))
            return ResponseEntity.ok(overdraftDashboardFilterService.getAllLoansByLastUpdatedOn(startDate, endDate,CommonUtil.pageable(page, size)
            )).getBody();
        return ResponseEntity.ok(dashboardFilterService.getAllLoansByLastUpdatedOn(startDate, endDate,CommonUtil.pageable(page, size)
        )).getBody();
    }

    @Operation(summary = "Cancel a Loan", description = "This endpoint cancels a loan by its ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Loan cancelled successfully", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "404",description = "Loan not found", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500",description = "Internal Server Error", content = { @Content(schema = @Schema()) })
    })
    @DeleteMapping(value = "/{loanId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> cancelLoan(@PathVariable("loanId") UUID loanId,
                                                                                  @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {
        try {
            if (isCorporateLoan(loanType))
                return ResponseEntity.ok(corporateDashboardFilterService.cancelLoan(loanId));
            else if (isOverdraftLoan(loanType))
                return ResponseEntity.ok(overdraftDashboardFilterService.cancelLoan(loanId));
            return ResponseEntity.ok(dashboardFilterService.cancelLoan(loanId));
        } catch (NotFoundException e) {
            throw new NotFoundException("Loan with loan id: "+loanId+" not found");
        } catch (Exception e) {
            throw new InternalErrorException("An error occurred while deleting the loan");
        }
    }
}
