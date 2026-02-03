package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.enums.LoanBookingType;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.model.lms.BulkUploadSummaryModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Response containing batch summary and list of bulk loan requests")
public class BulkLoanBatchResponse {

    @Schema(description = "Batch summary information")
    private BatchSummary summary;

    @Schema(description = "List of bulk loan requests in this batch")
    private List<BulkLoanRequestModel> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Summary information for a bulk loan upload batch")
    public static class BatchSummary {

        @Schema(description = "Unique batch identifier", example = "batch-123-456")
        private String batchId;

        @Schema(description = "Total number of records in the batch", example = "100")
        private Integer totalCount;

        @Schema(description = "Number of successfully processed records", example = "95")
        private Integer successfulCount;

        @Schema(description = "Number of failed records", example = "5")
        private Integer failedCount;

        @Schema(description = "Total principal amount of all loans in the batch", example = "5000000.00")
        private BigDecimal totalAmount;

        @Schema(description = "Current status of the batch (VALIDATED, FAILED, PROCESSING)", example = "VALIDATED")
        private String status;

        @Schema(description = "Type of loans in the batch", example = "INDIVIDUAL")
        private String loanType;

        @Schema(description = "Original uploaded file name", example = "bulk_loans_jan_2024.csv")
        private String fileName;

        @Schema(description = "Document management system file ID")
        private String fileId;

        @Schema(description = "URL to download the uploaded file")
        private String fileUrl;

        @Schema(description = "Stored file name in document management system")
        private String uploadFileName;

        @Schema(description = "User who created/uploaded the batch")
        private String createdBy;

        @Schema(description = "Timestamp when the batch was created")
        private Timestamp createdAt;

        @Schema(description = "Timestamp when the batch was last updated")
        private Timestamp updatedAt;

        @Schema(description = "Type of loan booking", example = "BOOKING")
        private LoanBookingType loanBookingType;

        @Schema(description = "UUID of the user who last modified the batch")
        private UUID lastModifiedById;

        @Schema(description = "Name of the user who last modified the batch")
        private String lastModifiedBy;

        @Schema(description = "Timestamp when the batch was last modified")
        private Timestamp lastModifiedDate;

        @Schema(description = "Name of the user who reviewed/approved the batch")
        private String reviewedBy;

        @Schema(description = "UUID of the user who reviewed/approved the batch")
        private UUID reviewedById;

        @Schema(description = "Timestamp when the batch was reviewed/approved")
        private Timestamp reviewedDate;

        /**
         * Create BatchSummary from BulkUploadSummaryModel entity.
         */
        public static BatchSummary fromEntity(BulkUploadSummaryModel entity) {
            if (entity == null) {
                return null;
            }
            return BatchSummary.builder()
                    .batchId(entity.getBatchId())
                    .totalCount(entity.getTotalCount())
                    .successfulCount(entity.getSuccessfulCount())
                    .failedCount(entity.getFailedCount())
                    .totalAmount(entity.getTotalAmount())
                    .status(entity.getStatus())
                    .loanType(entity.getLoanType())
                    .fileName(entity.getFileName())
                    .fileId(entity.getFileId())
                    .fileUrl(entity.getFileUrl())
                    .uploadFileName(entity.getUploadFileName())
                    .createdBy(entity.getCreatedBy())
                    .createdAt(entity.getCreatedAt())
                    .updatedAt(entity.getUpdatedAt())
                    .loanBookingType(entity.getLoanBookingType())
                    .lastModifiedById(entity.getLastModifiedById())
                    .lastModifiedBy(entity.getLastModifiedBy())
                    .lastModifiedDate(entity.getLastModifiedDate())
                    .reviewedBy(entity.getReviewedBy())
                    .reviewedById(entity.getReviewedById())
                    .reviewedDate(entity.getReviewedDate())
                    .build();
        }
    }
}
