package com.bazaratech.seabaas.client.audit;

import com.bazaratech.seabaas.client.user.DecodeDto;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "audit-logs-api", url = "${client.integrations.audit-logs-endpoint}", configuration = FeignClientConfig.class)
public interface AuditLogPublisherClient {
    @PostMapping(value = "${client.integrations.audit-logs-uri}/",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AuditResponseDto> publishLogs(@RequestBody AuditDto auditDto, @RequestHeader("Authorization") String token);
}
