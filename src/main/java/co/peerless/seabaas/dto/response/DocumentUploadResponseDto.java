package co.peerless.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.sql.Timestamp;
import java.util.UUID;

/**
 * DTO for document upload response.
 * This DTO is used to transfer document upload data without exposing the entity directly.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Document upload response data")
public class DocumentUploadResponseDto {

    @Schema(description = "Internal document upload record ID", example = "550e8400-e29b-41d4-a716-446655440000")
    private UUID id;

    @Schema(description = "Document ID from the document management service", example = "doc-12345")
    private String documentId;

    @Schema(description = "Storage key for the document", example = "uploads/2024/01/document.pdf")
    private String key;

    @Schema(description = "File name in storage", example = "document_20240101_123456.pdf")
    private String fileName;

    @Schema(description = "Original filename uploaded", example = "my_document.pdf")
    private String originalFilename;

    @Schema(description = "Type of document", example = "Others")
    private String documentType;

    @Schema(description = "Upload type category", example = "BULK_LOAN_TEMPLATE")
    private String uploadType;

    @Schema(description = "Storage provider ID")
    private String providerId;

    @Schema(description = "Storage provider name", example = "AWS_S3")
    private String providerName;

    @Schema(description = "Service that uploaded the document", example = "loan-management-service")
    private String serviceName;

    @Schema(description = "URL to access the document")
    private String url;

    @Schema(description = "Whether the upload was successful", example = "true")
    private Boolean success;

    @Schema(description = "Upload status message", example = "Document uploaded successfully")
    private String message;

    @Schema(description = "Tenant ID", example = "tenant-123")
    private String tenantId;

    @Schema(description = "Name of the user who created the document", example = "John Doe")
    private String createdBy;

    @Schema(description = "ID of the user who created the document")
    private UUID createdById;

    @Schema(description = "Date when the document was created", example = "2024-01-26T10:30:00")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = "UTC")
    private Timestamp dateCreated;
}
