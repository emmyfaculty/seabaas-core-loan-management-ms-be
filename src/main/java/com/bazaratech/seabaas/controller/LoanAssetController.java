package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.LoanAssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Tag(name = "Loan-Collateral", description = "Loan Collateral Management APIs")
@RestController
@RequestMapping("/api/v1/loans/loan-assets")
public class LoanAssetController {
    private final LoanAssetService loanAssetService;

    public LoanAssetController(LoanAssetService loanAssetService) {
        this.loanAssetService = loanAssetService;
    }

    @Operation(summary = "Save loan assets", description = "Save assets related to a loan", tags = { "loan-assets", "post" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @PostMapping(value = "/{loanId}",consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<ResponseBodyWrapperDto<LoanAssetDto>> saveLoanAssets(@PathVariable("loanId") UUID loanId,
                                                                          @RequestPart("assetDetails") String assetDetails,
                                                                          @RequestPart("files")List<MultipartFile> files){
        return ResponseEntity.ok(loanAssetService.saveLoanAssets(loanId,assetDetails, files));
    }

    @Operation(summary = "Get all loan assets", description = "Retrieve all assets related to a loan", tags = { "loan-assets", "get" })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) })
    })
    @GetMapping(value = "/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanAssetDto>>> getAllLoanAssets(@PathVariable("loanId") UUID loanId){

            return ResponseEntity.ok(loanAssetService.getAllLoanAssets(loanId));
    }


}
