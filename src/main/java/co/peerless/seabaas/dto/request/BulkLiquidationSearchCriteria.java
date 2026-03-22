package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LoanStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Search criteria for bulk loan liquidation request rows")
public class BulkLiquidationSearchCriteria {

    @Schema(description = "Batch ID to filter by", example = "batch-123")
    private String batchId;

    @Schema(description = "Request row ID to filter by")
    private UUID id;

    @Schema(description = "Loan liquidation row status", example = "VALIDATED")
    private LoanStatus status;

    @Schema(description = "List of row statuses to filter by", example = "[\"VALIDATED\", \"FAILED\"]")
    private List<String> statuses;

    @Schema(description = "Customer ID to filter by", example = "cust-456")
    private String customerId;

    @Schema(description = "Loan account to filter by", example = "LM0001")
    private String loanAccount;

    @Schema(description = "Customer name to filter by", example = "Jane Doe")
    private String customerName;

    @Schema(description = "Customer number to filter by", example = "000123")
    private String customerNumber;

    @Schema(description = "Product name to filter by", example = "Personal Loan")
    private String productName;

    @Schema(description = "Loan type to filter by", example = "INDIVIDUAL")
    private String loanType;

    @Schema(description = "Liquidation type to filter by", example = "FULL_LIQUIDATION")
    private LiquidationEvent liquidationType;

    @Schema(description = "Created date from (inclusive)", example = "2024-01-01")
    private LocalDate dateFrom;

    @Schema(description = "Created date to (inclusive)", example = "2024-12-31")
    private LocalDate dateTo;

    @Schema(description = "General search term across customer/account/batch fields", example = "LM0001")
    private String searchTerm;

    @Schema(description = "Filter deleted records", example = "false")
    @Builder.Default
    private Boolean isDeleted = false;
}
