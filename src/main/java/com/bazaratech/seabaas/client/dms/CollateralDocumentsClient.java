package com.bazaratech.seabaas.client.dms;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "fetch-collateral-documents-api", url = "${client.integrations.dms-fetch-collateral-endpoint}", configuration = FeignClientConfig.class)
public interface CollateralDocumentsClient {

    @GetMapping(value = "${client.integrations.dms-fetch-collateral-uri}/{collateralDocumentId}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<CollateralResponseWrapper> fetchCollaterals(@PathVariable("collateralDocumentId") UUID collateralDocumentId, @RequestHeader("Authorization") String token);
}
