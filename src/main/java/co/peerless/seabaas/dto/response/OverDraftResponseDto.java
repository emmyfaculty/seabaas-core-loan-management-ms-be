package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.model.lms.OverdraftSessionModel;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
public class OverDraftResponseDto {
    private String status;
    private String message;
    private InnerOverDraftResponseDto overdraftData;
    private List<OverdraftSessionModel> overdraftSessions;
}



