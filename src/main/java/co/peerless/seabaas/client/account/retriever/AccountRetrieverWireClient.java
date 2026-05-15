package co.peerless.seabaas.client.account.retriever;

import co.peerless.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Same contract and endpoint as {@link AccountRetrieverClient}, but registered under a
 * distinct Feign client name ({@code account-api-wire}) so {@code spring.cloud.openfeign.client.config}
 * does not apply {@link AccountRetrieverDecoder}. Use when CAMS wire balances (e.g. negative ASSETS)
 * must be observed without the ASSETS sign flip.
 */
@FeignClient(name = "account-api-wire", url = "${client.integrations.customer-account-endpoint}", configuration = FeignClientConfig.class)
public interface AccountRetrieverWireClient {

    @GetMapping(value = "${client.integrations.customer-account-balance-uri}?AccountNumber={accountNo}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountRetrieverResponseDto> fetchAccountDetails(@PathVariable("accountNo") String accountNo, @RequestHeader("Authorization") String token);
}
