package com.bazaratech.seabaas.client.account.closure;

import com.bazaratech.seabaas.configs.FeignClientConfig;

/**
 * Feign Client interface for interacting with the "account-closure-api" service.
 * <p>
 * This interface defines the contract for calling the external customer account service to close an account in CAMS
 * The Feign client is configured using the {@link FeignClientConfig} class and communicates with the service at the
 * URL specified by the property {@code client.integrations.customer-account-endpoint}.
 * </p>
 **/
public interface AccountClosureClient {
}
