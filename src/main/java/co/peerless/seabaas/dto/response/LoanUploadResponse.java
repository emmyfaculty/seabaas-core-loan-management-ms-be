package co.peerless.seabaas.dto.response;


import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@Schema(description = "Response for bulk loan upload operations")
public class LoanUploadResponse {
    @Schema(description = "Unique identifier for the batch upload", example = "batch-abc123")
    private String batchId;

    @Schema(description = "Total number of loan records in the upload", example = "10")
    private int totalCount;

    @Schema(description = "Number of successfully validated records", example = "8")
    private int successCount;

    @Schema(description = "Number of failed/invalid records", example = "2")
    private int failedCount;

    @Schema(description = "Message describing the upload result")
    private String message;

    @Schema(description = "List of failed loan records with reasons")
    private List<FailedLoanUpload> failedRecords;

    @Getter
    @Setter
    @Builder
    @Schema(description = "Details of a failed loan record")
    public static class FailedLoanUpload {
        @Schema(description = "Account number of the failed loan", example = "ACC12345")
        private String accountNumber;

        @Schema(description = "Customer ID associated with the failed loan", example = "CUST789")
        private String customerId;

        @Schema(description = "Reason for the failure", example = "Invalid account number format")
        private String failureReason;
    }
}
