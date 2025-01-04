package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.elasticsearch.LogEntry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.elasticsearch.client.ElasticsearchClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class ElasticSearchTransporter {
    private final ElasticsearchClient elasticsearchClient;
    private final ObjectMapper objectMapper;
    private static final Logger LOGGER = LoggerFactory.getLogger(ElasticSearchTransporter.class);

    @Value("${elasticsearch.index}")
    private String indexName;

    public ElasticSearchTransporter(ElasticsearchClient elasticsearchClient, ObjectMapper objectMapper) {
        this.elasticsearchClient = elasticsearchClient;
        this.objectMapper = objectMapper;
    }

    public void sendLog(LogEntry logEntry){
        CompletableFuture.runAsync(()->{
            try {
                Map<String, Object> logmap = objectMapper.convertValue(logEntry, Map.class);
            }catch (Exception e){

            }

        });

    }
}
