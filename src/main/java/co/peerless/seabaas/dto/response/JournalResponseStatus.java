package co.peerless.seabaas.dto.response;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class JournalResponseStatus {

    private String transactionId;
    private boolean is_posting_success;
    private String journal_response_body;
    private String responseDescription;
    private String error_message;
    private String responseCode;
}
