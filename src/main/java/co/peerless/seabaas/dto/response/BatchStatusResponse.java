package co.peerless.seabaas.dto.response;


import co.peerless.seabaas.enums.LoanBookingType;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BatchStatusResponse {
    private String batchId;
    private String fileId;
    private String loanType;
    private LoanBookingType loanBookingType;
    private int totalRecords;
    private int validRecords;
    private int invalidRecords;
    private long processedRecords;
    private String status;
}
