package co.peerless.seabaas.dto.response;


import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class LoanUploadResponse {
    private int count;
    private String message;
}
