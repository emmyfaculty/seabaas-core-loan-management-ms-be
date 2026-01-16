package co.peerless.seabaas.dto.response;


import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
public class LoanUploadResponse {
    private int totalCount;
    private int successCount;
    private int failedCount;
    private String message;
    private List<FailedLoanUpload> failedRecords;

    @Getter
    @Setter
    @Builder
    public static class FailedLoanUpload {
        private String accountNumber;
        private String customerId;
        private String failureReason;
    }
}
