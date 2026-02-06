package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.LoanStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Search criteria for bulk loan requests")
public class BulkLoanSearchCriteria {

    @Schema(description = "Batch ID to filter by", example = "batch-123")
    private String batchId;

    @Schema(description = "Validation status (PENDING, FAILED, APPROVED)", example = "PENDING")
    private String validationStatus;

    @Schema(description = "Loan status", example = "PENDING_APPROVAL")
    private LoanStatus status;

    @Schema(description = "List of statuses to filter by (VALIDATING, VALIDATED, PENDING_APPROVAL, APPROVED, REJECTED, FAILED)",
            example = "[\"PENDING_APPROVAL\", \"VALIDATED\"]")
    private List<String> statuses;

    @Schema(description = "Customer ID to filter by", example = "cust-456")
    private String customerId;

    @Schema(description = "Account number to filter by", example = "1234567890")
    private String accountNumber;

    @Schema(description = "Product name to filter by", example = "Personal Loan")
    private String productName;

    @Schema(description = "Loan type name to filter by", example = "INDIVIDUAL")
    private String loanTypeName;

    @Schema(description = "Created date from (inclusive)", example = "2024-01-01")
    private LocalDate dateFrom;

    @Schema(description = "Created date to (inclusive)", example = "2024-12-31")
    private LocalDate dateTo;

    @Schema(description = "Search term for general text search (customer name, account number)", example = "John")
    private String searchTerm;
}
