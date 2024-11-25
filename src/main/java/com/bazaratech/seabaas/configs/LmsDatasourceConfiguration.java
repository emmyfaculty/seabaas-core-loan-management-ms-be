package com.bazaratech.seabaas.configs;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;


@Configuration
public class LmsDatasourceConfiguration {

    @Bean
    @ConfigurationProperties("spring.datasource.lms")
    public DataSourceProperties lmsDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    public DataSource lmsDataSource() {
        return lmsDataSourceProperties()
                .initializeDataSourceBuilder()
                .build();
    }
}
