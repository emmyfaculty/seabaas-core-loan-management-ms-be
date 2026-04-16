package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.LoanBookingType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Search criteria for bulk loan operations. Fields apply differently by endpoint: "
        + "the bulk-loan summary list filters on batch summary row `lm_bulk_loan_booking.lm_status` (BulkUploadStatus). "
        + "Batch detail / item queries filter on per-request fields such as `LoanStatus` on each bulk loan request.")
public class BulkLoanSearchCriteria {

    @Schema(description = "Batch ID to filter by", example = "batch-123")
    private String batchId;

    @Schema(description = "Summary record ID to filter by", example = "b3f1a9a0-1234-5678-9abc-def012345678")
    private UUID id;

    @Schema(description = "Validation status (PENDING, FAILED, APPROVED)", example = "PENDING")
    private String validationStatus;

    @Schema(description = "Batch summary status for the paginated bulk-loan summary list (`lm_bulk_loan_booking.lm_status`, "
            + "see BulkUploadStatus). This is not per-loan LoanStatus. For a rejected batch use REJECTED; "
            + "CLOSED_REJECTED (loan-level) is accepted as an alias and mapped to REJECTED for summary queries.",
            example = "REJECTED")
    private String status;

    @Schema(description = "One or more batch summary statuses for the summary list (BulkUploadStatus / `lm_status`). "
            + "Combined with `status` into a single OR (`IN`) filter; do not send conflicting values in both expecting AND.",
            example = "[\"REJECTED\", \"PENDING_APPROVAL\"]")
    private List<String> statuses;

    @Schema(description = "Customer ID to filter by", example = "cust-456")
    private String customerId;

    @Schema(description = "Account number to filter by", example = "1234567890")
    private String accountNumber;

    @Schema(description = "Product name to filter by", example = "Personal Loan")
    private String productName;

    @Schema(description = "Loan type name to filter by", example = "INDIVIDUAL")
    private String loanTypeName;

    @Schema(description = "Loan type to filter by (summary)", example = "INDIVIDUAL")
    private String loanType;

    @Schema(description = "Loan booking type to filter by (summary)", example = "NEW")
    private LoanBookingType loanBookingType;

    @Schema(description = "Created date from (inclusive)", example = "2024-01-01")
    private LocalDate dateFrom;

    @Schema(description = "Created date to (inclusive)", example = "2024-12-31")
    private LocalDate dateTo;

    @Schema(description = "Search term for general text search (customer name, account number)", example = "John")
    private String searchTerm;

    @Schema(description = "Total count to filter by (summary)", example = "100")
    private Integer totalCount;

    @Schema(description = "Successful count to filter by (summary)", example = "90")
    private Integer successfulCount;

    @Schema(description = "Failed count to filter by (summary)", example = "10")
    private Integer failedCount;

    @Schema(description = "Total amount to filter by (summary)", example = "500000.00")
    private BigDecimal totalAmount;

    @Schema(description = "File name to filter by (summary)", example = "bulk_loans.csv")
    private String fileName;

    @Schema(description = "File ID to filter by (summary)", example = "file-123")
    private String fileId;

    @Schema(description = "File URL to filter by (summary)", example = "https://example.com/file.csv")
    private String fileUrl;

    @Schema(description = "Upload file name to filter by (summary)", example = "upload.csv")
    private String uploadFileName;

    @Schema(description = "Created by to filter by (summary)", example = "user123")
    private String createdBy;

    @Schema(description = "Created date from (inclusive) for summary", example = "2024-01-01")
    private LocalDate createdAtFrom;

    @Schema(description = "Created date to (inclusive) for summary", example = "2024-12-31")
    private LocalDate createdAtTo;

    @Schema(description = "Updated date from (inclusive) for summary", example = "2024-01-01")
    private LocalDate updatedAtFrom;

    @Schema(description = "Updated date to (inclusive) for summary", example = "2024-12-31")
    private LocalDate updatedAtTo;

    @Schema(description = "Last modified by ID to filter by (summary)", example = "b3f1a9a0-1234-5678-9abc-def012345678")
    private UUID lastModifiedById;

    @Schema(description = "Last modified by to filter by (summary)", example = "user123")
    private String lastModifiedBy;

    @Schema(description = "Last modified date from (inclusive) for summary", example = "2024-01-01")
    private LocalDate lastModifiedDateFrom;

    @Schema(description = "Last modified date to (inclusive) for summary", example = "2024-12-31")
    private LocalDate lastModifiedDateTo;

    @Schema(description = "Reviewed by to filter by (summary)", example = "reviewer1")
    private String reviewedBy;

    @Schema(description = "Reviewer branch to filter by (summary)", example = "MAIN")
    private String reviewerBranch;

    @Schema(description = "Reviewed by ID to filter by (summary)", example = "b3f1a9a0-1234-5678-9abc-def012345678")
    private UUID reviewedById;

    @Schema(description = "Reviewed date from (inclusive) for summary", example = "2024-01-01")
    private LocalDate reviewedDateFrom;

    @Schema(description = "Reviewed date to (inclusive) for summary", example = "2024-12-31")
    private LocalDate reviewedDateTo;

    @Schema(description = "Filter deleted records", example = "false")
    @Builder.Default
    private Boolean isDeleted = false;
}
