package co.peerless.seabaas.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.sql.Timestamp;
import java.util.UUID;

/**
 * DTO for searching documents with multiple optional criteria.
 * All fields are optional to allow flexible search combinations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for searching documents with flexible criteria")
public class DocumentSearchRequest {

    @Schema(description = "Document ID from the document management service", example = "doc-12345")
    private String documentId;

    @Schema(description = "File name or partial file name", example = "loan_template.xlsx")
    private String fileName;

    @Schema(description = "Original filename", example = "bulk_loan_upload.xlsx")
    private String originalFilename;

    @Schema(description = "Type of document (e.g., Others, PDF, Excel)", example = "Others")
    private String documentType;

    @Schema(description = "Upload type to categorize the document", example = "BULK_LOAN_TEMPLATE")
    private String uploadType;

    @Builder.Default
    @Schema(description = "Page number (0-indexed) for pagination", example = "0")
    private Integer page = 0;

    @Builder.Default
    @Schema(description = "Number of results per page", example = "20")
    private Integer size = 20;

    @Builder.Default
    @Schema(description = "Field to sort by", example = "dateCreated")
    private String sortBy = "dateCreated";

    @Builder.Default
    @Schema(description = "Sort direction (ASC or DESC)", example = "DESC", allowableValues = {"ASC", "DESC"})
    private String sortDirection = "DESC";
}
