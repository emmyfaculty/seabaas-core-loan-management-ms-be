package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.ApprovalStatus;
import co.peerless.seabaas.util.annotations.ValidEnum;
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
@Schema(description = "Request for bulk interest rate approval by batch ID")
public class BulkInterestUpdateApprovalRequest {
    @NotBlank(message = "Batch ID is required")
    @Schema(description = "The batch ID of the bulk upload to approve", requiredMode = Schema.RequiredMode.REQUIRED)
    private String batchId;

    @NotBlank(message = "Status is required")
    @ValidEnum(enumClass = ApprovalStatus.class,
            message = "Invalid loanBookingType: value should be APPROVE or REJECT")
    @Schema(description = "The approval status (APPROVE or REJECT)", requiredMode = Schema.RequiredMode.REQUIRED)
    private String status;

    @Schema(description = "Optional reviewer comment for the approval/rejection decision", example = "All documentation verified and approved")
    private String comment;
}
