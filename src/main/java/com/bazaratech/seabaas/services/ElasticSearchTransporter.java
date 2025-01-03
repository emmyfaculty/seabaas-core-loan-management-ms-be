package com.bazaratech.seabaas.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.elasticsearch.client.ElasticsearchClient;
import org.elasticsearch.client.RestHighLevelClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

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
}
