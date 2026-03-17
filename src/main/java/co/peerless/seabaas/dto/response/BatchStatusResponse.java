package co.peerless.seabaas.dto.response;


import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BatchStatusResponse {
    private String batchId;
    private int totalRecords;
    private int validRecords;
    private int invalidRecords;
    private int processedRecords;
    private String status;
}
