package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.LoanAssetService;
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

@RestController
@RequestMapping("/api/v1/loans/loan-assets")
public class LoanAssetController {
    private final LoanAssetService loanAssetService;

    public LoanAssetController(LoanAssetService loanAssetService) {
        this.loanAssetService = loanAssetService;
    }

    @PostMapping(value = "/{loanId}",consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<ResponseBodyWrapperDto<LoanAssetDto>> saveLoanAssets(@PathVariable("loanId") UUID loanId,
                                                                          @RequestPart("assetDetails") String assetDetails,
                                                                          @RequestPart("files")List<MultipartFile> files){
        return ResponseEntity.ok(loanAssetService.saveLoanAssets(loanId,assetDetails, files));
    }


    @GetMapping(value = "/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanAssetDto>>> getAllLoanAssets(@PathVariable("loanId") UUID loanId){

            return ResponseEntity.ok(loanAssetService.getLoanAssets(loanId));
    }


}
