package co.peerless.seabaas.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request for bulk interest update review by batch ID. Updates all VALIDATED loans in the batch to PENDING_APPROVAL status.")
public class BulkInterestUpdateReviewRequest {
    @NotBlank(message = "Batch ID is required")
    @Schema(
            description = "The batch ID of the bulk upload to review",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "550e8400-e29b-41d4-a716-446655440000"
    )
    private String batchId;

    @Schema(
            description = "The review status (optional, for tracking purposes)",
            example = "REVIEWED"
    )
    private String status;

    @Schema(
            description = "Optional reviewer comment for the review decision",
            example = "All documentation verified and ready for approval"
    )
    private String comment;
}
