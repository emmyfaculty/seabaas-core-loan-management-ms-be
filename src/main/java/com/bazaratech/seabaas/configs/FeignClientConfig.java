package com.bazaratech.seabaas.configs;

import com.bazaratech.seabaas.client.product.CustomErrorDecoder;
import com.bazaratech.seabaas.services.LoanService;
import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static com.bazaratech.seabaas.services.LoanService.tokenMap;

@Configuration
public class FeignClientConfig {

    @Bean
    public ErrorDecoder errorDecoder() {
        return new CustomErrorDecoder();
    }

    // taking this out cos it might cause issues later on
    // @Bean
    // public RequestInterceptor bearerTokenInterceptor() {
    //     return requestTemplate -> {
    //         requestTemplate.header("Authorization", "Bearer " + tokenMap.getOrDefault("ACCESS_TOKEN","token") );
    //     };
    // }

}

