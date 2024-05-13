package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.services.CorporateLoanAssetService;
import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.services.LoanAssetService;
import com.bazaratech.seabaas.util.CommonUtil;
import com.google.gson.Gson;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.repository.query.Param;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Loan-Collateral", description = "Loan Collateral Management APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans/loan-assets")
public class LoanAssetController {
    private final LoanAssetService loanAssetService;
    private final CorporateLoanAssetService corporateLoanAssetService;
    private final HttpServletRequest httpServletRequest;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

    public LoanAssetController(LoanAssetService loanAssetService, AuthTokenValidatorService authTokenValidatorService, CorporateLoanAssetService corporateLoanAssetService, HttpServletRequest httpServletRequest, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.loanAssetService = loanAssetService;
        this.corporateLoanAssetService = corporateLoanAssetService;
        this.httpServletRequest = httpServletRequest;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @Operation(summary = "Save loan assets", description = "Save assets related to a loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)),
                    @Content(mediaType = "application/json", schema = @Schema(implementation = LoanAssetDto.class))

            }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE}, produces = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ResponseBodyWrapperDto<LoanAssetDto>> saveLoanAssets(
                                                                               @RequestPart("assetDetails") String assetDetails,
                                                                               @RequestPart("files") List<MultipartFile> files,
                                                                               @RequestHeader("Authorization") String authorizationHeader,
                                                                               @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                               HttpServletRequest httpServletRequest) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        try {
            LoanAssetDto request = new Gson().fromJson(assetDetails,LoanAssetDto.class);
            if (isCorporateLoan(loanType))
                return ResponseEntity.ok(corporateLoanAssetService.saveLoanAssets(request,files,httpServletRequest,userProfile,token));
            return ResponseEntity.ok(loanAssetService.saveLoanAssets(request, files, httpServletRequest, userProfile, token));
        }catch (Exception e){
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: "+e.getMessage());
        }
    }

    @Operation(summary = "Get all loan assets", description = "Retrieve all assets related to a loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class))}),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanAssetDto>>> loanAssets(@RequestParam(name = "loanId") UUID loanId,
                                                                                 @RequestHeader("Authorization") String authorizationHeader,
                                                                                 @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                 HttpServletRequest httpServletRequest) {

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanAssetService.getAllLoanAssets(loanId,httpServletRequest,userProfile,token));

        return ResponseEntity.ok(loanAssetService.getAllLoanAssets(loanId, httpServletRequest, userProfile, token));
    }

    @Operation(summary = "Delete loan assets by Id", description = "Delete asset by id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class))}),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @DeleteMapping(value = "/{collateralId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanAssetDto>>> deleteLoanAssets(@PathVariable(name = "collateralId") UUID collateralId,
                                                                                       @RequestHeader("Authorization") String authorizationHeader,
                                                                                       @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                       HttpServletRequest httpServletRequest) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanAssetService.cancelLoanAsset(collateralId,httpServletRequest,userProfile,token));
        return ResponseEntity.ok(loanAssetService.cancelLoanAsset(collateralId,httpServletRequest, userProfile, token));
    }
}
