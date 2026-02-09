package co.peerless.seabaas.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request to delete bulk loan summary and all associated requests")
public class DeleteBulkLoanSummaryRequest {

    @Schema(description = "List of batch IDs to delete",
            example = "[\"64948f92-6e0c-46a6-9867-484bc349d9df\", \"74948f92-6e0c-46a6-9867-484bc349d9df\"]")
    private List<String> batchIds;
}
