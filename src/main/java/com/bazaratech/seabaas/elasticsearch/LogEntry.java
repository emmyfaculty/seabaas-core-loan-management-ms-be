package com.bazaratech.seabaas.elasticsearch;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Document(indexName = "#{@environment.getProperty('elasticsearch.index')}")
public class LogEntry {
}
