package co.peerless.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class BulkValidationResponse {
    private String batchId;
    private List<LoanInterestRateDtoV2> records;
}
