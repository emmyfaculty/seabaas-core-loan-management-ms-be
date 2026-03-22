package co.peerless.seabaas.services;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.mapper.DocumentUploadMapper;
import co.peerless.seabaas.dto.request.DocumentSearchRequest;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.DocumentUploadResponseDto;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.DocumentUploadModel;
import co.peerless.seabaas.repository.lms.DocumentUploadRepository;
import co.peerless.seabaas.specification.DocumentUploadSpecification;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.RenamedMultipartFile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DocumentUploadService {

    public static final String UPLOAD_TYPE_BULK_LOAN_TEMPLATE = "BULK_LOAN_TEMPLATE";

    @Autowired
    private LoggerUtil log;

    private final DocumentUploadClient documentUploadClient;
    private final DocumentUploadRepository documentUploadRepository;
    private final DocumentUploadMapper documentUploadMapper;
    private final String loanManagementBaseUrl;

    public DocumentUploadService(DocumentUploadClient documentUploadClient,
                                  DocumentUploadRepository documentUploadRepository,
                                  DocumentUploadMapper documentUploadMapper,
                                  @Value("${loan-management-base-url}") String loanManagementBaseUrl) {
        this.documentUploadClient = documentUploadClient;
        this.documentUploadRepository = documentUploadRepository;
        this.documentUploadMapper = documentUploadMapper;
        this.loanManagementBaseUrl = loanManagementBaseUrl;
    }

    /**
     * Upload a bulk loan template document to the document management service and save the response.
     *
     * @param file         The file to upload
     * @param providerName Storage provider name (e.g., AWS_S3)
     * @param documentType Type of document being uploaded
     * @param serviceName  Name of the service uploading the document
     * @param base64String Optional base64 encoded string of the file
     * @return DocumentUploadModel containing the saved upload response
     */
    public DocumentUploadModel uploadBulkLoanTemplate(MultipartFile file,
                                                       String providerName,
                                                       String documentType,
                                                       String serviceName,
                                                       String base64String) {
        return uploadAndSaveDocument(file, providerName, documentType, serviceName, base64String, UPLOAD_TYPE_BULK_LOAN_TEMPLATE);
    }

    /**
     * Upload a document to the document management service and save the response.
     *
     * @param file         The file to upload
     * @param providerName Storage provider name (e.g., AWS_S3)
     * @param documentType Type of document being uploaded
     * @param serviceName  Name of the service uploading the document
     * @param base64String Optional base64 encoded string of the file
     * @param uploadType   Type of upload (e.g., BULK_LOAN_TEMPLATE)
     * @return DocumentUploadModel containing the saved upload response
     */
    public DocumentUploadModel uploadAndSaveDocument(MultipartFile file,
                                                      String providerName,
                                                      String documentType,
                                                      String serviceName,
                                                      String base64String,
                                                      String uploadType) {

        MultipartFile fileToUpload = new RenamedMultipartFile(file,
                generateUploadFileName(file.getOriginalFilename(), uploadType));
        log.info("Uploading document to document management service: {}, uploadType: {}", fileToUpload.getOriginalFilename(), uploadType);

        DocumentUploadResponse response = documentUploadClient.uploadDocument(
                fileToUpload,
                providerName,
                documentType,
                serviceName,
                base64String != null ? base64String : ""
        );

        if (response == null) {
            log.error("Document upload returned null response");
            throw new BadRequestException("Failed to upload document: null response from service");
        }

        if (!response.isSuccess()) {
            String errorMessage = response.getMessage() != null ? response.getMessage() : "Unknown error";
            log.error("Document upload returned unsuccessful response: {}", errorMessage);
            throw new BadRequestException("Failed to upload document: " + errorMessage);
        }

        if (response.getData() != null && response.getData().getOriginalFilename() != null && !response.getData().getOriginalFilename().isBlank()) {
            response.getData().setFileName(response.getData().getOriginalFilename());
        }

        log.info("Document uploaded successfully, saving response to database");

        DocumentUploadModel savedModel = saveDocumentUploadResponse(response, uploadType);

        log.info("Document upload response saved with id: {}", savedModel.getId());

        return savedModel;
    }

    /**
     * Save a document record (including its content as a base64 string) directly into this service database,
     * without uploading to the document management service.
     *
     * @param file         The file to save
     * @param providerName Storage provider name (kept for metadata compatibility)
     * @param documentType Type of document being saved
     * @param serviceName  Name of the service saving the document
     * @param base64String Optional base64 encoded string of the file; if not provided, it is derived from {@code file}
     * @param uploadType   Type of upload (e.g., BULK_LOAN_TEMPLATE)
     * @return The saved DocumentUploadModel
     */
    public DocumentUploadModel saveDocumentToDatabase(MultipartFile file,
                                                      String providerName,
                                                      String documentType,
                                                      String serviceName,
                                                      String base64String,
                                                      String uploadType) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is required");
        }

        String blob;
        if (base64String != null && !base64String.isBlank()) {
            blob = base64String;
        } else {
            try {
                blob = Base64.getEncoder().encodeToString(file.getBytes());
            } catch (IOException e) {
                throw new BadRequestException("Failed to read file content: " + e.getMessage());
            }
        }

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        DocumentUploadModel model = DocumentUploadModel.builder()
                .success(true)
                .message("Saved to database")
                .uploadType(uploadType)
                .tenantId(userProfile.getTenant_id())
                .createdBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()))
                .createdById(userProfile.getId())
                .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                .build();

        model.setProviderName(providerName);
        model.setDocumentType(documentType);
        model.setServiceName(serviceName);
        model.setOriginalFilename(file.getOriginalFilename());
        model.setFileName(generateUploadFileName(file.getOriginalFilename(), uploadType));
        model.setBlobString(blob);

        DocumentUploadModel saved = documentUploadRepository.save(model);
        // Persist the download path as url so clients can fetch the file from this service
        saved.setUrl(buildDownloadUrl(saved.getId()));
        return documentUploadRepository.save(saved);
    }

    public byte[] getSavedDocumentBytes(UUID id) {
        DocumentUploadModel model = getDocumentUploadById(id);
        if (model.getBlobString() == null || model.getBlobString().isBlank()) {
            throw new BadRequestException("File content not stored in database for id: " + id);
        }
        return decodeBase64(model.getBlobString());
    }

    private byte[] decodeBase64(String raw) {
        String base64 = raw.trim();
        // Allow data URI format: data:<mime>;base64,<payload>
        int commaIdx = base64.indexOf(',');
        if (base64.startsWith("data:") && commaIdx > -1) {
            base64 = base64.substring(commaIdx + 1);
        }
        try {
            return Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid base64 content: " + e.getMessage());
        }
    }

    private String buildDownloadUrl(UUID id) {
        String path = "/api/v1/documents/download/" + id;
        if (loanManagementBaseUrl == null || loanManagementBaseUrl.isBlank()) {
            return path;
        }
        String base = loanManagementBaseUrl.trim();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + path;
    }

    private String generateUploadFileName(String originalFileName, String uploadType) {
        String extension = "";
        if (originalFileName != null) {
            int extensionIndex = originalFileName.lastIndexOf('.');
            if (extensionIndex > -1 && extensionIndex < originalFileName.length() - 1) {
                extension = originalFileName.substring(extensionIndex);
            }
        }
        String baseName = (uploadType == null || uploadType.isBlank()) ? "DOCUMENT" : uploadType.trim();
        return baseName + extension;
    }

    /**
     * Save a DocumentUploadResponse to the database.
     *
     * @param response   The DocumentUploadResponse to save
     * @param uploadType Type of upload (e.g., BULK_LOAN_TEMPLATE)
     * @return The saved DocumentUploadModel
     */
    public DocumentUploadModel saveDocumentUploadResponse(DocumentUploadResponse response, String uploadType) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        DocumentUploadModel model = DocumentUploadModel.builder()
                .success(response.isSuccess())
                .message(response.getMessage())
                .uploadType(uploadType)
                .tenantId(userProfile.getTenant_id())
                .createdBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()))
                .createdById(userProfile.getId())
                .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                .build();

        if (response.getData() != null) {
            DocumentUploadResponse.DocumentData data = response.getData();
            model.setDocumentId(data.getId());
            model.setKey(data.getKey());
            model.setFileName(data.getFileName());
            model.setOriginalFilename(data.getOriginalFilename());
            model.setDocumentType(data.getDocumentType());
            model.setProviderId(data.getProviderId());
            model.setProviderName(data.getProviderName());
            model.setServiceName(data.getServiceName());
            model.setUrl(data.getUrl());
            model.setBlobString(data.getBlobString());
        }

        return documentUploadRepository.save(model);
    }

    /**
     * Get a document upload record by its ID.
     *
     * @param id The UUID of the document upload record
     * @return The DocumentUploadModel if found
     * @throws BadRequestException if not found
     */
    public DocumentUploadModel getDocumentUploadById(UUID id) {
        return documentUploadRepository.findById(id)
                .orElseThrow(() -> new BadRequestException("Document upload not found with ID: " + id));
    }

    /**
     * Get a document upload record by its document ID (from the DMS).
     *
     * @param documentId The document ID from the document management service
     * @return Optional containing the DocumentUploadModel if found
     */
    public Optional<DocumentUploadModel> getDocumentUploadByDocumentId(String documentId) {
        return documentUploadRepository.findByDocumentId(documentId);
    }

    /**
     * Get all document uploads by service name.
     *
     * @param serviceName The service name
     * @return List of DocumentUploadModel records
     */
    public List<DocumentUploadModel> getDocumentUploadsByServiceName(String serviceName) {
        return documentUploadRepository.findByServiceName(serviceName);
    }

    /**
     * Get all document uploads by document type.
     *
     * @param documentType The document type
     * @return List of DocumentUploadModel records
     */
    public List<DocumentUploadModel> getDocumentUploadsByDocumentType(String documentType) {
        return documentUploadRepository.findByDocumentType(documentType);
    }

    /**
     * Get all document uploads by upload type.
     *
     * @param uploadType The upload type (e.g., BULK_LOAN_TEMPLATE)
     * @return List of DocumentUploadModel records
     */
    public List<DocumentUploadModel> getDocumentUploadsByUploadType(String uploadType) {
        return documentUploadRepository.findByUploadType(uploadType);
    }

    /**
     * Get all document uploads by the user who created them.
     *
     * @param createdById The UUID of the user who created the uploads
     * @return List of DocumentUploadModel records
     */
    public List<DocumentUploadModel> getDocumentUploadsByCreatedById(UUID createdById) {
        return documentUploadRepository.findByCreatedById(createdById);
    }

    /**
     * Get the latest bulk loan template upload.
     *
     * @return The latest DocumentUploadModel with upload type BULK_LOAN_TEMPLATE
     * @throws BadRequestException if no bulk loan template is found
     */
    public DocumentUploadModel getLatestDocumentByUploadType(String uploadType) {
        return documentUploadRepository.findFirstByUploadTypeOrderByDateCreatedDesc(uploadType)
                .orElseThrow(() -> new BadRequestException("No document found for upload type: " + uploadType));
    }

    public DocumentUploadModel getLatestBulkLoanTemplate() {
        return getLatestDocumentByUploadType(UPLOAD_TYPE_BULK_LOAN_TEMPLATE);
    }

    /**
     * Search for documents using flexible criteria with pagination and sorting.
     * This method allows combining multiple search criteria dynamically.
     * Returns DTOs instead of entities for better API design.
     *
     * @param searchRequest The search criteria including filters, pagination, and sorting parameters
     * @return Page of DocumentUploadResponseDto records matching the search criteria
     */
    public Page<DocumentUploadResponseDto> searchDocuments(DocumentSearchRequest searchRequest) {
        log.info("Searching documents with criteria: uploadType={}, documentType={}, serviceName={}, createdById={}",
                searchRequest.getUploadType(),
                searchRequest.getDocumentType());

        // Create specification from search criteria
        Specification<DocumentUploadModel> specification = DocumentUploadSpecification.getSearchSpecification(searchRequest);

        // Create pageable with sorting
        Sort sort = Sort.by(
                "ASC".equalsIgnoreCase(searchRequest.getSortDirection()) ? Sort.Direction.ASC : Sort.Direction.DESC,
                searchRequest.getSortBy()
        );

        Pageable pageable = PageRequest.of(
                searchRequest.getPage() != null ? searchRequest.getPage() : 0,
                searchRequest.getSize() != null ? searchRequest.getSize() : 20,
                sort
        );

        // Execute search with specification and pagination
        Page<DocumentUploadModel> entityPage = documentUploadRepository.findAll(specification, pageable);

        log.info("Document search returned {} results out of {} total", entityPage.getNumberOfElements(), entityPage.getTotalElements());

        // Convert entity page to DTO page
        return documentUploadMapper.toDto(entityPage);
    }
}
