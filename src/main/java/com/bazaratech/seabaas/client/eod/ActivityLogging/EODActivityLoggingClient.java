
package com.bazaratech.seabaas.client.eod.ActivityLogging;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.request.EODLogDto;

@FeignClient(name = "eod-activity-logging-api", url = "${client.integrations.end-of-cycle-log-endpoint}", configuration = FeignClientConfig.class)
public interface EODActivityLoggingClient {

    @PostMapping(value = "${client.integrations.end-of-cycle-log-trigger-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> logEODActivity(@RequestBody EODLogDto eodLogDto);
}