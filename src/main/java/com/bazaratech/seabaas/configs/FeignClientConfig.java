package com.bazaratech.seabaas.configs;

import com.bazaratech.seabaas.client.product.CustomErrorDecoder;
import com.bazaratech.seabaas.services.LoanService;
import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeignClientConfig {

    //private static final String BEARER_TOKEN = "YourBearerTokenHere";

    @Bean
    public ErrorDecoder errorDecoder() {
        return new CustomErrorDecoder();
    }

    @Bean
    public RequestInterceptor bearerTokenInterceptor() {
        return requestTemplate -> {
            requestTemplate.header("Authorization", "Bearer " + LoanService.tokenMap.get("ACCESS_TOKEN") );
        };
    }

}

