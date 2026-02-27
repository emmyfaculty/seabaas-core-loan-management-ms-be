package co.peerless.seabaas.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request to delete bulk loan requests")
public class DeleteBulkLoanRequest {

    @Schema(description = "List of bulk loan request IDs to delete", 
            example = "[\"550e8400-e29b-41d4-a716-446655440000\", \"550e8400-e29b-41d4-a716-446655440001\"]",
            required = true)
    private List<UUID> requestIds;
}
