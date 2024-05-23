package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.model.LoanAssetModel;
import com.bazaratech.seabaas.repository.LoanAssetRepository;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CorporateLoanAssetService {
    private final LoanAssetRepository loanAssetRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    LocalDateTime startTime = LocalDateTime.now();
    Map<String, String> changedFields = new HashMap<>();
@Autowired
    public CorporateLoanAssetService(LoanAssetRepository loanAssetRepository, ModelMapper modelMapper, SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService) {
        this.loanAssetRepository = loanAssetRepository;
    this.modelMapper = modelMapper;
    this.systemsAuditUtil = systemsAuditUtil;
    this.auditLogPublisherService = auditLogPublisherService;
}


    public ResponseBodyWrapperDto<LoanAssetDto> saveLoanAssets(LoanAssetDto assets, List<MultipartFile> files,
                                                                        HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token){

    startTime = LocalDateTime.now();
    if (!files.isEmpty()) {
            assets.setDocumentContent(convertFilesToBase64(files));
        }else{
            log.error("CorporateLoanAssetService | saveLoanAssets | Error: No file has been uploaded");
            throw new BadRequestException("No file has been uploaded.");
        }
        LoanAssetModel loanAssetModel = loanAssetRepository.save(modelMapper.map(assets, LoanAssetModel.class));
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(assets),"",startTime,"create-loan-assets",changedFields.toString());
        return new ResponseBodyWrapperDto<>(createResponseStatus(),convertModelToDto(loanAssetModel));
    }

    public ResponseBodyWrapperDto<List<LoanAssetDto>> getAllLoanAssets(UUID loanId,
                                                                       HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {
        startTime = LocalDateTime.now();
        try {
            List<LoanAssetDto> loanAssetDto = new ArrayList<>();
            if (loanAssetRepository.findAllByRequestId(loanId).size() > 0) {
                loanAssetDto = loanAssetRepository.findAllByRequestId(loanId)
                        .stream()
                        .map(this::convertModelToDto)
                        .toList();
            } else {
                loanAssetDto = loanAssetRepository.findAllByLoanId(loanId)
                        .stream()
                        .map(this::convertModelToDto)
                        .toList();
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "", startTime, "retrieve-loan-assets", changedFields.toString());

            return new ResponseBodyWrapperDto<>(createResponseStatus(), loanAssetDto);
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "", startTime, "retrieve-loan-asset", changedFields.toString());
            //log.info("CorporateLoanAssetService | retrieveLoanAssets | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.error("CorporateLoanAssetService | retrieveLoanAssets | Error: Oops! Something went wrong. Contact system administrator: " + e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getMessage());
        }
    }

    public ResponseBodyWrapperDto<List<LoanAssetDto>> cancelLoanAsset(UUID collateralId,
                                                                      HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {
    LocalDateTime startTime = LocalDateTime.now();
    try {
            Optional<LoanAssetModel> loanAssets = loanAssetRepository.findByCollateralId(collateralId);

            if (loanAssets.isPresent()) {
                loanAssetRepository.deleteById(collateralId);
            }
         systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"cancel-loan-assets",changedFields.toString());
        //log.info("CorporateLoanAssetService | cancelLoanAsset | AuditLog Response: {}", new Gson().toJson(responseDto));
        } catch (Exception e) {
         systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "","",startTime,"cancel-loan-assets",changedFields.toString());
        //log.info("CorporateLoanAssetService | cancelLoanAsset | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.error("CorporateLoanAssetService | cancelLoanAsset | Error: Oops! Something went wrong. Contact system administrator: "+e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getMessage());
        }
        return new ResponseBodyWrapperDto<>(createResponseStatus(), null);
    }


    private ResponseStatusDto createResponseStatus() {
        ResponseStatusDto responseStatusDto = new ResponseStatusDto();
        responseStatusDto.setStatusCode("0");
        responseStatusDto.setStatusDesc("Success");

        return responseStatusDto;
    }

    public LoanAssetDto convertModelToDto(LoanAssetModel loanAssetModel) {
        return modelMapper.map(loanAssetModel, LoanAssetDto.class);
    }
    private String convertFilesToBase64(List<MultipartFile> files) {
        // Convert each file's content to base64 and collect into a list
        List<String> base64Contents = files.stream()
                .map(this::convertFileToBase64)
                .collect(Collectors.toList());

        // Join the list of base64 contents into a single string
        return String.join(",", base64Contents);
    }

    @SneakyThrows
    private String convertFileToBase64(MultipartFile file) {
        byte[] fileContentBytes = file.getBytes();
        return Base64.getEncoder().encodeToString(fileContentBytes);
    }
    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }
}
