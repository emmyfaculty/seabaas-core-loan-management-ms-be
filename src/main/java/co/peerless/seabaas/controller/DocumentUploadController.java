package co.peerless.seabaas.controller;

import co.peerless.seabaas.dto.mapper.DocumentUploadMapper;
import co.peerless.seabaas.dto.request.DocumentSearchRequest;
import co.peerless.seabaas.dto.response.DocumentUploadResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.DocumentUploadType;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.DocumentUploadModel;
import co.peerless.seabaas.services.DocumentUploadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.UUID;

@Tag(name = "Document-Upload", description = "Document Upload APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/documents")
@Validated
@Slf4j
public class DocumentUploadController {

    private final DocumentUploadService documentUploadService;
    private final DocumentUploadMapper documentUploadMapper;

    public DocumentUploadController(DocumentUploadService documentUploadService,
                                     DocumentUploadMapper documentUploadMapper) {
        this.documentUploadService = documentUploadService;
        this.documentUploadMapper = documentUploadMapper;
    }

    @Operation(
            summary = "Upload document",
            description = "Uploads a document to the document management service with a specified upload type. " +
                    "The file is stored and a URL is returned for accessing the uploaded document. " +
                    "Common upload types include: BULK_LOAN_TEMPLATE, SUPPORTING_DOCUMENT, etc.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Document uploaded successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid file or parameters",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error uploading document",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> uploadDocument(
            @Parameter(
                    description = "File to upload",
                    required = true,
                    content = @Content(mediaType = "application/octet-stream")
            )
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "Storage provider name (e.g., AWS_S3)", required = true)
            @RequestParam("providerName") String providerName,
            @Parameter(description = "Type of document being uploaded (e.g., Others)", required = true)
            @RequestParam("documentType") String documentType,
            @Parameter(description = "Name of the service uploading the document", required = true)
            @RequestParam("serviceName") String serviceName,
            @Parameter(description = "Upload type to categorize the document", required = true,
                    schema = @Schema(implementation = DocumentUploadType.class))
            @RequestParam("uploadType") DocumentUploadType uploadType,
            @Parameter(description = "If true, save the file content in this service DB (lm_document_upload) instead of uploading to DMS")
            @RequestParam(value = "save", required = false, defaultValue = "false") boolean save,
            @Parameter(description = "Optional base64 encoded string of the file")
            @RequestParam(value = "base64String", required = false) String base64String) {
        try {
            String uploadTypeValue = uploadType.name();
            log.info("Processing document: {} with uploadType: {}, saveToDb={}", file.getOriginalFilename(), uploadTypeValue, save);

            DocumentUploadModel savedDocument = save
                    ? documentUploadService.saveDocumentToDatabase(file, providerName, documentType, serviceName, base64String, uploadTypeValue)
                    : documentUploadService.uploadAndSaveDocument(file, providerName, documentType, serviceName, base64String, uploadTypeValue);

            log.info("Document processed successfully with id: {}, uploadType: {}, saveToDb={}", savedDocument.getId(), uploadTypeValue, save);

            // Convert entity to DTO
            DocumentUploadResponseDto responseDto = documentUploadMapper.toDto(savedDocument);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseDto));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error processing document: {}", e.getMessage(), e);
            throw new BadRequestException("Error processing document: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Download a DB-saved document",
            description = "Downloads a document saved in this service DB (lm_document_upload.lm_blob_string).",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "File downloaded successfully",
                    content = @Content(mediaType = "application/octet-stream")
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Document not found or file content not stored in DB",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping(value = "/download/{id}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<byte[]> downloadSavedDocument(@PathVariable("id") UUID id) {
        DocumentUploadModel model = documentUploadService.getDocumentUploadById(id);
        byte[] bytes = documentUploadService.getSavedDocumentBytes(id);

        String filename = resolveDownloadFilename(model);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }

    private String resolveDownloadFilename(DocumentUploadModel model) {
        String sourceName = model.getOriginalFilename();
        if (sourceName == null || sourceName.isBlank()) {
            sourceName = model.getFileName();
        }

        String extension = "";
        if (sourceName != null) {
            int extensionIndex = sourceName.lastIndexOf('.');
            if (extensionIndex > -1 && extensionIndex < sourceName.length() - 1) {
                extension = sourceName.substring(extensionIndex);
            }
        }

        String uploadType = model.getUploadType();
        if (DocumentUploadType.BULK_LOAN_TEMPLATE.name().equals(uploadType)) {
            return "Bulk loan booking" + extension;
        }
        if (DocumentUploadType.BULK_LOAN_LIQUIDATION_TEMPLATE.name().equals(uploadType)) {
            return "Bulk loan liquidation" + extension;
        }
        if (DocumentUploadType.BULK_LOAN_INTEREST_RATE_CHANGE_TEMPLATE.name().equals(uploadType)) {
            return "Bulk loan interest rate modification" + extension;
        }

        if (model.getOriginalFilename() != null && !model.getOriginalFilename().isBlank()) {
            return model.getOriginalFilename();
        }
        if (model.getFileName() != null && !model.getFileName().isBlank()) {
            return model.getFileName();
        }
        return "document";
    }

    @Operation(
            summary = "Get latest bulk loan template",
            description = "Retrieves the most recently uploaded bulk loan template document.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Latest bulk loan template retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "No bulk loan template found",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping("/bulk-loan-template/latest")
    public ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponseDto>> getLatestBulkLoanTemplate(
            @RequestParam(value = "uploadType", required = false) String uploadTypeParam,
            HttpServletRequest request) {
        try {
            // When multiple uploadType params are passed, use the last one (explicit override wins)
            String uploadTypeValue = uploadTypeParam;
            String[] uploadTypeValues = request.getParameterValues("uploadType");
            if (uploadTypeValues != null && uploadTypeValues.length > 1) {
                uploadTypeValue = uploadTypeValues[uploadTypeValues.length - 1];
                log.debug("Multiple uploadType params received, using last value: {}", uploadTypeValue);
            } else if (uploadTypeValue == null || uploadTypeValue.isBlank()) {
                uploadTypeValue = DocumentUploadType.BULK_LOAN_TEMPLATE.name();
            }

            DocumentUploadType uploadType;
            try {
                uploadType = DocumentUploadType.valueOf(uploadTypeValue.trim());
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Invalid uploadType: " + uploadTypeValue +
                        ". Valid values: " + Arrays.toString(DocumentUploadType.values()));
            }

            log.info("Fetching latest template for uploadType: {}", uploadType);

            DocumentUploadModel latestTemplate = documentUploadService.getLatestDocumentByUploadType(uploadType.name());

            log.info("Latest template retrieved with id: {} for uploadType: {}", latestTemplate.getId(), uploadType);

            // Convert entity to DTO
            DocumentUploadResponseDto responseDto = documentUploadMapper.toDto(latestTemplate);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseDto));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error fetching latest template for uploadType {}: {}", uploadTypeParam, e.getMessage(), e);
            throw new BadRequestException("Error fetching latest template: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Search documents with flexible criteria",
            description = "Search for documents using multiple optional query parameters including documentId, fileName, " +
                    "uploadType, documentType, serviceName, createdById, date ranges, and more. " +
                    "All parameters are optional and can be combined. Results are paginated and sortable. " +
                    "Example: /api/v1/documents/search?uploadType=BULK_LOAN_TEMPLATE&documentType=Others&page=0&size=20",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Documents retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Page.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid search criteria",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error searching documents",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping("/search")
    public ResponseEntity<ResponseBodyWrapperDto<Page<DocumentUploadResponseDto>>> searchDocuments(
            @Parameter(description = "Document ID from the document management service", example = "doc-12345")
            @RequestParam(required = false) String documentId,
            @Parameter(description = "File name or partial file name", example = "loan_template.xlsx")
            @RequestParam(required = false) String fileName,
            @Parameter(description = "Original filename", example = "bulk_loan_upload.xlsx")
            @RequestParam(required = false) String originalFilename,
            @Parameter(description = "Type of document", example = "Others")
            @RequestParam(required = false) String documentType,
            @Parameter(description = "Upload type to categorize the document", example = "BULK_LOAN_TEMPLATE")
            @RequestParam(required = false) String uploadType,
            @Parameter(description = "Page number (0-indexed)", example = "0")
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @Parameter(description = "Number of results per page", example = "20")
            @RequestParam(required = false, defaultValue = "20") Integer size,
            @Parameter(description = "Field to sort by", example = "dateCreated")
            @RequestParam(required = false, defaultValue = "dateCreated") String sortBy,
            @Parameter(description = "Sort direction (ASC or DESC)", example = "DESC")
            @RequestParam(required = false, defaultValue = "DESC") String sortDirection) {
        try {
            // Build search request from query parameters
            DocumentSearchRequest searchRequest = DocumentSearchRequest.builder()
                    .documentId(documentId)
                    .fileName(fileName)
                    .originalFilename(originalFilename)
                    .documentType(documentType)
                    .uploadType(uploadType)
                    .page(page)
                    .size(size)
                    .sortBy(sortBy)
                    .sortDirection(sortDirection)
                    .build();

            log.info("Searching documents with criteria: documentId={}, documentType={}, uploadType={}, page={}, size={}",
                    documentId, documentType, uploadType, page, size);

            Page<DocumentUploadResponseDto> documents = documentUploadService.searchDocuments(searchRequest);

            log.info("Document search returned {} results out of {} total",
                    documents.getNumberOfElements(),
                    documents.getTotalElements());

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), documents));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error searching documents: {}", e.getMessage(), e);
            throw new BadRequestException("Error searching documents: " + e.getMessage());
        }
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}
