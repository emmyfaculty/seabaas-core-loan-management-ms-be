
package co.peerless.seabaas.client.eod.EndofCycleNotification;

import co.peerless.seabaas.configs.FeignClientConfig;
import co.peerless.seabaas.dto.request.EODEndNotificationDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "eod-activity-end-notification-api", url = "${client.integrations.end-of-cycle-notificatiion-endpoint}", configuration = FeignClientConfig.class)
public interface EODActivityEndNotificationClient {

    @PostMapping(value = "${client.integrations.end-of-cycle-notification-uri:}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> logEODEndActivityNotification(@RequestBody EODEndNotificationDto eodEndNotificationDto);
}