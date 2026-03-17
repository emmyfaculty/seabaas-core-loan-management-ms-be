package co.peerless.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class BulkRequestReviewResponse {
    private UUID requestId;
    private String responseMessage;
}
