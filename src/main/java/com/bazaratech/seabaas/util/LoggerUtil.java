package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.services.ElasticSearchTransporter;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
public class LoggerUtil {
    private final ElasticSearchTransporter elasticSearchTransporter;

    public LoggerUtil(ElasticSearchTransporter elasticSearchTransporter) {
        this.elasticSearchTransporter = elasticSearchTransporter;
    }
}
