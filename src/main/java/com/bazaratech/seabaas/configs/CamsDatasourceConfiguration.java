package com.bazaratech.seabaas.configs;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CamsDatasourceConfiguration {

    @Bean
    @ConfigurationProperties("spring.datasource.cams")
    public DataSourceProperties camsDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    public DataSource camsDataSource() {
        return camsDataSourceProperties()
                .initializeDataSourceBuilder()
                .build();
    }
}
