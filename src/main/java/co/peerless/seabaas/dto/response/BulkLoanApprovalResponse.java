package co.peerless.seabaas.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.sql.Timestamp;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Response for bulk loan approval")
public class BulkLoanApprovalResponse {

    @Schema(description = "The batch ID that was processed")
    private String batchId;

    @Schema(description = "Total number of loans in the batch")
    private int totalCount;

    @Schema(description = "Number of successfully approved loans")
    private int approvedCount;

    @Schema(description = "Number of failed approvals")
    private int failedCount;

    @Schema(description = "Status message")
    private String message;

    @Schema(description = "Name of the person who reviewed/approved the batch")
    private String reviewedBy;

    @Schema(description = "UUID of the person who reviewed/approved the batch")
    private UUID reviewedById;

    @Schema(description = "Timestamp when the batch was reviewed/approved")
    private Timestamp reviewedDate;
}
