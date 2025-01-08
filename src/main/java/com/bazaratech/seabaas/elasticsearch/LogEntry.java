package com.bazaratech.seabaas.elasticsearch;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.elasticsearch.annotations.Document;

import java.time.Instant;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Document(indexName = "#{@environment.getProperty('elasticsearch.index')}")
public class LogEntry {
    private String level;
    private String message;
    private String logger;
    @JsonProperty("@timestamp")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant timestamp = Instant.now();

    @JsonProperty("@version")
    private String version = "1";

    public LogEntry( String level, String message, String logger) {
        this.level = level;
        this.message = message;
        this.logger = logger;
        this.timestamp = Instant.now();
    }
}
