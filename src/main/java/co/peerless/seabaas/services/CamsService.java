package co.peerless.seabaas.services;


import co.peerless.seabaas.client.cams.CamClient;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.util.LoggerUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class CamsService {

    private final CamClient camClient;
    private LoggerUtil log;
    public CamsService(CamClient camClient) {
        this.camClient = camClient;
    }

    public EocDateChangeResponse.Value eocDate() {
        try {
            ResponseEntity<EocDateChangeResponse> responseDto = camClient.getBusinessDate();
            if (responseDto.getStatusCode().value() == 200 && Objects.requireNonNull(responseDto.getBody()).getResponseCode().equals("000")) {
                return responseDto.getBody().getValue();
            } else {
                log.error("Error retrieving business date  details from cams: " + Objects.requireNonNull(responseDto.getBody()).getMessage() + " " +responseDto.getBody().getErrorMessage());
                throw new BadRequestException("Error retrieving fiscal period details for Loan Request");
            }
        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error retrieving fiscal period details: " + e.getMessage());
            throw new BadRequestException("Error retrieving fiscal period details for Loan Request");

        }
    }
}
