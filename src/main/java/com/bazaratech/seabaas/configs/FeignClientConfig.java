package com.bazaratech.seabaas.configs;

import com.bazaratech.seabaas.client.product.CustomErrorDecoder;
import feign.Logger;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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


    @Bean
    Logger.Level feignLoggerLevel() {
        return Logger.Level.FULL;
    }
}

