package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.audit.AuditResponseDto;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.model.LoanAssetModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import com.bazaratech.seabaas.repository.LoanAssetRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
public class LoanAssetService {
    private final LoanAssetRepository loanAssetRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
    private final SystemEventsAuditService systemEventsAuditService;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
@Autowired
    public LoanAssetService(LoanAssetRepository loanAssetRepository, LoanRepository loanRepository, ModelMapper modelMapper, SystemEventsAuditService systemEventsAuditService, SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService) {
        this.loanAssetRepository = loanAssetRepository;
    this.modelMapper = modelMapper;
    this.systemEventsAuditService = systemEventsAuditService;
    this.systemsAuditUtil = systemsAuditUtil;
    this.auditLogPublisherService = auditLogPublisherService;
}


    public ResponseBodyWrapperDto<LoanAssetDto> saveLoanAssets(LoanAssetDto assets, List<MultipartFile> files, RequestBodyWrapperDto request,
                                                               HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token){

    LocalDateTime startTime = LocalDateTime.now();
    if (!files.isEmpty()) {
            assets.setDocumentContent(convertFilesToBase64(files));
        }else{
            log.error("LoanAssetService | saveLoanAssets | Error: No file has been uploaded");
            throw new BadRequestException("No file has been uploaded.");
        }
        LoanAssetModel loanAssetModel = loanAssetRepository.save(modelMapper.map(assets, LoanAssetModel.class));
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"create-loan-assets");
        //log.info("LoanAssetService | saveLoanAssets | AuditLog Response: {}", new Gson().toJson(responseDto));
        recordSystemsAuditEvent(request, "saveLoanAssets",null, LoanActivityState.IN_REVIEW, httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatus(),convertModelToDto(loanAssetModel));
    }

    public ResponseBodyWrapperDto<List<LoanAssetDto>> getAllLoanAssets(UUID loanId, RequestBodyWrapperDto request
            , HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token){
    LocalDateTime startTime = LocalDateTime.now();
    try {
            List<LoanAssetDto> loanAssetDto = loanAssetRepository.findByLoanId(loanId)
                    .stream()
                    .map(model -> {
                         systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"retrieve-loan-assets");
                        //log.info("LoanAssetService | retrieveLoanAssets | AuditLog Response: {}", new Gson().toJson(responseDto));
                        recordSystemsAuditEvent(request, "getAllLoanAssets", model.getLoanId(), LoanActivityState.IN_REVIEW, httpServletRequest);
                        return convertModelToDto(model);
                    })
                    .toList();

            return new ResponseBodyWrapperDto<>(
                    createResponseStatus(),
                    loanAssetDto);
        }catch (Exception e){
             systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"retrieve-loan-asset");
            //log.info("LoanAssetService | retrieveLoanAssets | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.error("LoanAssetService | retrieveLoanAssets | Error: Oops! Something went wrong. Contact system administrator: "+e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: "+e.getMessage());
        }
    }

    public ResponseBodyWrapperDto<List<LoanAssetDto>> cancelLoanAsset(UUID collateralId, RequestBodyWrapperDto request
            , HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {
    LocalDateTime startTime = LocalDateTime.now();
    try {
            Optional<LoanAssetModel> loanAssets = loanAssetRepository.findByCollateralId(collateralId);

            if (loanAssets.isPresent()) {
                loanAssetRepository.deleteById(collateralId);
            }
         systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"cancel-loan-assets");
        //log.info("LoanAssetService | cancelLoanAsset | AuditLog Response: {}", new Gson().toJson(responseDto));
            recordSystemsAuditEvent(request, "cancelLoanAsset", null, LoanActivityState.DELETED, httpServletRequest);
        } catch (Exception e) {
         systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, new Gson().toJson(request),"",startTime,"cancel-loan-assets");
        //log.info("LoanAssetService | cancelLoanAsset | AuditLog Response: {}", new Gson().toJson(responseDto));
            log.error("LoanAssetService | cancelLoanAsset | Error: Oops! Something went wrong. Contact system administrator: "+e.getMessage());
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
    @Async
    protected void recordSystemsAuditEvent(RequestBodyWrapperDto request, String eventName, UUID loanId, LoanActivityState eventType, HttpServletRequest httpServletRequest) {
        SystemEventsAuditModel systemEventsAuditModel = new SystemEventsAuditModel();
        systemEventsAuditModel.setDateCreated(getCurrentTimestamp());
        systemEventsAuditModel.setEventDescription(eventName);
        systemEventsAuditModel.setEventType(eventType);
        systemEventsAuditModel.setLoanId(loanId);
        systemEventsAuditModel.setDetails(new Gson().toJson(request));
        systemEventsAuditModel.setActorId(request.getPermission().getUser().getId());
        systemEventsAuditModel.setActorUsername(request.getPermission().getUser().getUsername());
        systemEventsAuditModel.setCreatedBy(request.getPermission().getUser().getUsername());
        systemEventsAuditModel.setAccessIpAddress(httpServletRequest.getRemoteAddr());
        systemEventsAuditModel.setUserAgent(httpServletRequest.getHeader("User-Agent"));

        systemEventsAuditService.createEvent(systemEventsAuditModel);
    }
}
