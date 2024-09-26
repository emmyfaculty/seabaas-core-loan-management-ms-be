package com.bazaratech.seabaas.util;

import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Getter
@Setter
public class Configurations {
    @Value("${proc.retry-count}")
    public long retryCount;

    @Value("${proc.retry-duration}")
    public long retryDurationInMinutes;

    @Value("${proc.consumer-delay}")
    public long consumerDelay;
    @Value("${proc.requestTimeoutsInSeconds}")
    public long timeoutInSeconds;

    @Value("${proc.pickedStatus}")
    private String pickedStatus;

    @Value("${proc.disbursedStatus}")
    private String disbursedStatus;
    @Value("${spring.redis.lock-expiration-in-seconds}")
    private String lockExpirationInSeconds;

}
