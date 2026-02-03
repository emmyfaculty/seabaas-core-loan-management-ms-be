package co.peerless.seabaas.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Statistics for bulk upload summaries")
public class BulkUploadStatsResponse {

    @Schema(description = "Total number of all batches")
    private long totalBatches;

    @Schema(description = "Total number of approved batches")
    private long approvedBatches;

    @Schema(description = "Total number of pending approval batches")
    private long pendingApprovalBatches;

    @Schema(description = "Total number of rejected batches")
    private long rejectedBatches;

    @Schema(description = "Total number of failed batches")
    private long failedBatches;

    @Schema(description = "Total number of validated batches")
    private long validatedBatches;

    @Schema(description = "Total number of validating batches")
    private long validatingBatches;


}
