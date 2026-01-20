package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Paginated response containing optional batch summary and bulk loan requests")
public class BulkLoanPageResponse {

    @Schema(description = "Batch summary information (only present when filtering by batchId)")
    private BulkLoanBatchResponse.BatchSummary summary;

    @Schema(description = "Paginated list of bulk loan requests")
    private Page<BulkLoanRequestModel> items;
}
