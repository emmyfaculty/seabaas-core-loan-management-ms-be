package com.bazaratech.seabaas.services;

import co.elastic.clients.elasticsearch.core.IndexResponse;
import co.elastic.clients.json.JsonData;
import com.bazaratech.seabaas.elasticsearch.LogEntry;
import com.fasterxml.jackson.databind.ObjectMapper;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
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
                Map<String, Object> logMap = objectMapper.convertValue(logEntry, Map.class);
               IndexRequest<JsonData> request = IndexRequest.of(builder -> builder.index(indexName).document(JsonData.of(logMap))
               );
                IndexResponse response = elasticsearchClient.index(request);
                LOGGER.info("Log successfully sent to Elasticsearch: {}", logEntry);
                LOGGER.debug("Elasticsearch response: {}", response.result().jsonValue());
            } catch (IOException e) {
                LOGGER.error("Unable to push log to Elasticsearch due to an IO exception: {}", e.getMessage());
            } catch (Exception e){
                LOGGER.error("Unexpected error while pushing log to Elasticsearch: {}", e.getMessage());
            }
        });

    }
}
