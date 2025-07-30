package co.peerless.seabaas.client.cams;

import co.peerless.seabaas.configs.FeignClientConfig;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;


@FeignClient(name = "cams-api", url = "${client.integrations.cams-endpoint}", configuration = FeignClientConfig.class)
public interface CamClient {
    @GetMapping(value = "${client.integrations.cams-get-business-date-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<EocDateChangeResponse> getBusinessDate();
}