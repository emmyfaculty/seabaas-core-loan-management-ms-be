package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.configs.PropConfigs;
import com.bazaratech.seabaas.dto.LoanAssetDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.model.LoanAssetModel;
import com.bazaratech.seabaas.repository.LoanAssetRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.errors.MinioException;
import io.minio.http.Method;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class LoanAssetService {
    private final LoanAssetRepository loanAssetRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    Map<String, String> changedFields = new HashMap<>();
    private final PropConfigs propConfigs;

    @Autowired
    public LoanAssetService(LoanAssetRepository loanAssetRepository, ModelMapper modelMapper, SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService, PropConfigs propConfigs) {
        this.loanAssetRepository = loanAssetRepository;
        this.modelMapper = modelMapper;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.propConfigs = propConfigs;
    }

    public ResponseBodyWrapperDto<LoanAssetDto> saveLoanAssets(LoanAssetDto assets, List<MultipartFile> files,
                                                               HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {


        //assetName --> UNIQUE
        LocalDateTime startTime = LocalDateTime.now();
        if (!files.isEmpty()) {
            files.forEach(file -> {
                try {
                    uploadFile(file, propConfigs.getCollateralBucketName(), assets);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            //assets.setDocumentContent(convertFilesToBase64(files));

        } else {
            log.error("LoanAssetService | saveLoanAssets | Error: No file has been uploaded");
            throw new BadRequestException("No file has been uploaded.");
        }
        LoanAssetModel loanAsset = modelMapper.map(assets, LoanAssetModel.class);
        LoanAssetModel loanAssetModel = loanAssetRepository.save(loanAsset);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, new Gson().toJson(assets), "", startTime, "create-loan-assets", changedFields.toString(), null);

        return new ResponseBodyWrapperDto<>(createResponseStatus(), convertModelToDto(loanAssetModel));
    }


    private LoanAssetDto uploadFile(MultipartFile file, String bucketName, LoanAssetDto assets) throws Exception {
        String objectName = assets.getAssetName();

        try {
            // Create a minioClient with the MinIO server playground, its access key and secret key.
            MinioClient minioClient =
                    MinioClient.builder()
                            .endpoint(propConfigs.getMinioEndpoint(), propConfigs.getMinioSecurePort(), propConfigs.getIsMinioEndpointSecure())
                            .credentials(propConfigs.getMinioAccessKey(), propConfigs.getMinioSecretKey())
                            .build();

            // Create 'loan-management' bucket if not exist.
            boolean found =
                    minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
            if (!found) {
                // Make a new bucket called 'loan-management'.
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
            }

            try (InputStream inputStream = file.getInputStream()) {
                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(bucketName)
                                .object(objectName)
                                .stream(inputStream, file.getSize(), -1)
                                .contentType(file.getContentType())
                                .build()
                );
                log.info("LoanAssetService | uploadFile | Successful upload.");
            }

            var url = getCollateralUrl(minioClient, objectName);
            log.info("LoanAssetService | uploadFile | Collateral URL: {} ", url);
            assets.setFileUrl(url);
            assets.setLinkExpiryTime(generateLinkExpiryTime());

        } catch (MinioException e) {
            log.error("LoanAssetService | uploadFile | Error occurred: " + e);
            log.error("LoanAssetService | uploadFile | HTTP trace: " + e.httpTrace());
        }

        return assets;
    }

    private String getCollateralUrl(MinioClient minioClient, String fileName) {
        String url = "";
        try {
            url = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(propConfigs.getCollateralBucketName())
                            .object(fileName)
                            .expiry(12, TimeUnit.HOURS) // URL expiry duration
                            .build());

            log.info("LoanAssetService | getCollateralUrl | Presigned Collateral URL: " + url);

        } catch (Exception e) {
            log.error("LoanAssetService | getCollateralUrl | An error occurred: {}", e.getMessage());
        }
        return url;
    }


    public ResponseBodyWrapperDto<List<LoanAssetDto>> getAllLoanAssets(UUID loanId,
                                                                       HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {
        LocalDateTime startTime = LocalDateTime.now();
        try {
            MinioClient minioClient =
                    MinioClient.builder()
                            .endpoint(propConfigs.getMinioEndpoint(), propConfigs.getMinioSecurePort(), propConfigs.getIsMinioEndpointSecure())
                            .credentials(propConfigs.getMinioAccessKey(), propConfigs.getMinioSecretKey())
                            .build();

            List<LoanAssetDto> loanAssetDto = loanAssetRepository.findAllByRequestId(loanId)
                    .stream()
                    .map(model -> {
                        if (model.getLinkExpiryTime() < System.currentTimeMillis()) {
                            //generate new links
                            String url = getCollateralUrl(minioClient, model.getAssetName());
                            model.setFileUrl(url);
                            model.setLinkExpiryTime(generateLinkExpiryTime());

                            model = loanAssetRepository.save(model);
                        }

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "", startTime, "retrieve-loan-assets", changedFields.toString(), CommonUtil.safeUUIDConverter(loanId));
                        return convertModelToDto(model);
                    })
                    .toList();

            return new ResponseBodyWrapperDto<>(createResponseStatus(), loanAssetDto);
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "", startTime, "retrieve-loan-asset", changedFields.toString(), CommonUtil.safeUUIDConverter(loanId));
            log.error("LoanAssetService | retrieveLoanAssets | Error: Oops! Something went wrong. Contact system administrator: " + e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Contact system administrator: " + e.getMessage());
        }
    }

    private long generateLinkExpiryTime() {
        return System.currentTimeMillis() + (11 * 60 * 60 * 1000);
    }

    public ResponseBodyWrapperDto<List<LoanAssetDto>> cancelLoanAsset(UUID collateralId,
                                                                      HttpServletRequest httpServletRequest, UserProfileDto userProfile, String token) {
        LocalDateTime startTime = LocalDateTime.now();
        try {
            Optional<LoanAssetModel> loanAssets = loanAssetRepository.findByCollateralId(collateralId);

            if (loanAssets.isPresent()) {
                loanAssetRepository.deleteById(collateralId);
            }
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "", startTime, "cancel-loan-assets", changedFields.toString(), null);
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, token, userProfile, httpServletRequest, "", "", startTime, "cancel-loan-assets", changedFields.toString(), null);
            log.error("LoanAssetService | cancelLoanAsset | Error: Oops! Something went wrong. Contact system administrator: " + e.getMessage());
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
