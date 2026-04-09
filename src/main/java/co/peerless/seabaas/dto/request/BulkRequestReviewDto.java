package co.peerless.seabaas.dto.request;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.List;

@Getter
@Setter
@ToString
public class BulkRequestReviewDto {
    private String batchId;
    private List<RequestReviewDto> reviews;
}
