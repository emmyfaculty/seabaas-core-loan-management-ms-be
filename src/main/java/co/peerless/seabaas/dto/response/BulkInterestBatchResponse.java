package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.enums.LoanBookingType;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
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
@Schema(description = "Response containing batch summary and list of bulk interest update requests")
public class BulkInterestBatchResponse {
    @Schema(description = "Batch summary information")
    private BulkInterestBatchResponse.BatchSummary summary;

    @Schema(description = "List of bulk interest update requests in this batch")
    private List<BatchItem> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Response item for a bulk interest update request")
    public static class BatchItem {
        @Schema(description = "Unique request identifier")
        private UUID requestId;

        @Schema(description = "Unique batch identifier", example = "batch-123-456")
        private String batchId;

        @Schema(description = "Loan account number")
        private String loanAccount;

        @Schema(description = "Customer identifier")
        private String customerId;

        @Schema(description = "Customer name")
        private String customerName;

        @Schema(description = "Customer number")
        private String customerNumber;

        @Schema(description = "Current interest rate")
        private BigDecimal interestRate;

        @Schema(description = "Requested new interest rate")
        private BigDecimal newInterestRate;

        @Schema(description = "Whether the uploaded row is valid")
        private boolean valid;

        @Schema(description = "Validation or processing message")
        private String message;

        @Schema(description = "Failure or review reason")
        private String failureReason;

        @Schema(description = "Whether the row has been processed")
        private boolean processed;

        @Schema(description = "Current request status")
        private LoanStatus requestStatus;

        @Schema(description = "Current loan status")
        private LoanStatus status;

        @Schema(description = "Current application stage")
        private LoanActivityState applicationStage;

        @Schema(description = "Timestamp when the row was created")
        private Timestamp dateCreated;

        @Schema(description = "Name of the reviewer")
        private String reviewedBy;

        @Schema(description = "UUID of the reviewer")
        private UUID reviewedById;

        @Schema(description = "Timestamp when the row was reviewed")
        private Timestamp reviewedDate;

        public static BatchItem fromEntity(LoanInterestUploadModel entity) {
            if (entity == null) {
                return null;
            }
            return BatchItem.builder()
                    .requestId(entity.getRequestId())
                    .batchId(entity.getBatchId())
                    .loanAccount(entity.getLoanAccount())
                    .customerId(entity.getCustomerId())
                    .customerName(entity.getCustomerName())
                    .customerNumber(entity.getCustomerNumber())
                    .interestRate(entity.getInterestRate())
                    .newInterestRate(entity.getNewInterestRate())
                    .valid(entity.isValid())
                    .message(entity.getMessage())
                    .failureReason(entity.getReason())
                    .processed(entity.isProcessed())
                    .requestStatus(entity.getRequestStatus())
                    .status(entity.getStatus())
                    .applicationStage(entity.getApplicationStage())
                    .dateCreated(entity.getDateCreated())
                    .reviewedBy(entity.getReviewedBy())
                    .reviewedById(entity.getReviewedById())
                    .reviewedDate(entity.getReviewedDate())
                    .build();
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Summary information for a bulk interest upload batch")
    public static class BatchSummary {

        @Schema(description = "Unique batch identifier", example = "batch-123-456")
        private String batchId;

        @Schema(description = "Total number of records in the batch", example = "100")
        private Integer totalCount;

        @Schema(description = "Number of successfully processed records", example = "95")
        private Integer successfulCount;

        @Schema(description = "Number of failed records", example = "5")
        private Integer failedCount;

        @Schema(description = "Total liquidation amount of all requests in the batch", example = "5000000.00")
        private BigDecimal totalAmount;

        @Schema(description = "Current status of the batch", example = "PENDING_APPROVAL")
        private String status;

        @Schema(description = "Type of loans in the batch", example = "INDIVIDUAL")
        private String loanType;

        @Schema(description = "Type of loan booking", example = "INTEREST_RATE_MODIFICATION")
        private LoanBookingType loanBookingType;

        @Schema(description = "Original uploaded file name", example = "bulk_interest_update_apr_2026.csv")
        private String fileName;

        @Schema(description = "Document management system file ID")
        private String fileId;

        @Schema(description = "URL to download the uploaded file")
        private String fileUrl;

        @Schema(description = "Stored file name in document management system")
        private String uploadFileName;

        @Schema(description = "User who created/uploaded the batch")
        private String createdBy;

        @Schema(description = "UUID of the user who created the batch")
        private UUID createdById;

        @Schema(description = "Timestamp when the batch was created")
        private Timestamp createdAt;

        @Schema(description = "Timestamp when the batch was last updated")
        private Timestamp updatedAt;

        @Schema(description = "UUID of the user who last modified the batch")
        private UUID lastModifiedById;

        @Schema(description = "Name of the user who last modified the batch")
        private String lastModifiedBy;

        @Schema(description = "Timestamp when the batch was last modified")
        private Timestamp lastModifiedDate;

        @Schema(description = "Name of the user who reviewed/approved the batch")
        private String reviewedBy;

        @Schema(description = "Branch of the reviewer")
        private String reviewerBranch;

        @Schema(description = "UUID of the user who reviewed/approved the batch")
        private UUID reviewedById;

        @Schema(description = "Timestamp when the batch was reviewed/approved")
        private Timestamp reviewedDate;

        public static BulkInterestBatchResponse.BatchSummary fromEntity(BulkLoanSummaryModel entity) {
            if (entity == null) {
                return null;
            }
            return BulkInterestBatchResponse.BatchSummary.builder()
                    .batchId(entity.getBatchId())
                    .totalCount(entity.getTotalCount())
                    .successfulCount(entity.getSuccessfulCount())
                    .failedCount(entity.getFailedCount())
                    .totalAmount(entity.getTotalAmount())
                    .status(entity.getStatus())
                    .loanType(entity.getLoanType())
                    .loanBookingType(entity.getLoanBookingType())
                    .fileName(entity.getFileName())
                    .fileId(entity.getFileId())
                    .fileUrl(entity.getFileUrl())
                    .uploadFileName(entity.getUploadFileName())
                    .createdBy(entity.getCreatedBy())
                    .createdById(entity.getCreatedById())
                    .createdAt(entity.getDateCreated())
                    .updatedAt(entity.getDateUpdated())
                    .lastModifiedById(entity.getLastModifiedById())
                    .lastModifiedBy(entity.getLastModifiedBy())
                    .lastModifiedDate(entity.getLastModifiedDate())
                    .reviewedBy(entity.getReviewedBy())
                    .reviewerBranch(entity.getReviewerBranch())
                    .reviewedById(entity.getReviewedById())
                    .reviewedDate(entity.getReviewedDate())
                    .build();
        }
    }
}
