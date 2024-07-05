package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Loan-Collateral", description = "Loan Collateral Management APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans/loan-assets")
public class LoanAssetController {
    private final LoanAssetService loanAssetService;
    private final HttpServletRequest httpServletRequest;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

    public LoanAssetController(LoanAssetService loanAssetService, HttpServletRequest httpServletRequest, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.loanAssetService = loanAssetService;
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
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanAssetDto>>> saveCollateralMetadata(
            @RequestBody List<LoanAssetDto> request,
            @RequestHeader("Authorization") String authorizationHeader,
            HttpServletRequest httpServletRequest) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        try {
            return ResponseEntity.ok(loanAssetService.saveCollateralMetadata(request, httpServletRequest, userProfile, token));
        }catch (Exception e){
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: "+e.getMessage());
        }
    }


    @Deprecated
    @Operation(summary = "Save loan assets", description = "Save assets related to a loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)),
                    @Content(mediaType = "application/json", schema = @Schema(implementation = LoanAssetDto.class))

            }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/old",consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE}, produces = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ResponseBodyWrapperDto<LoanAssetDto>> saveLoanAssets(
                                                                               @RequestPart("assetDetails") String assetDetails,
                                                                               @RequestPart("files") List<MultipartFile> files,
                                                                               @RequestHeader("Authorization") String authorizationHeader,
                                                                               HttpServletRequest httpServletRequest) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        try {
            LoanAssetDto request = new Gson().fromJson(assetDetails,LoanAssetDto.class);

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
    @GetMapping(value = "/findByRequestId/{requestId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanAssetDto>>> loanAssets(@PathVariable(name = "requestId") UUID requestId,
                                                                                 @RequestHeader("Authorization") String authorizationHeader,
                                                                                 HttpServletRequest httpServletRequest) {

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanAssetService.getAllLoanAssets(requestId, httpServletRequest, userProfile, token));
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
                                                                                       HttpServletRequest httpServletRequest) {
        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        return ResponseEntity.ok(loanAssetService.cancelLoanAsset(collateralId,httpServletRequest, userProfile, token));
    }
}
