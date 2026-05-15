package co.peerless.seabaas.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Result of a bulk liquidation request delete operation")
public class BulkLiquidationDeleteResponse {

    @Schema(description = "IDs of requests that were successfully deleted")
    private List<UUID> deleted;

    @Schema(description = "Requests that could not be deleted, with the reason for each")
    private List<FailedItem> failed;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "A request that failed to delete")
    public static class FailedItem {

        @Schema(description = "ID of the request that failed")
        private UUID id;

        @Schema(description = "Reason the delete was rejected")
        private String reason;
    }
}
