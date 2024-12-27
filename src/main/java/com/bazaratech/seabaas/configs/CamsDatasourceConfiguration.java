package com.bazaratech.seabaas.configs;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class CamsDatasourceConfiguration {

    @Bean
    @ConfigurationProperties("spring.datasource.cams")
    public DataSourceProperties camsDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(name = "camsDataSource")
    @ConfigurationProperties("spring.datasource.cams.hikari")
    public DataSource camsDataSource() {
        return camsDataSourceProperties()
                .initializeDataSourceBuilder()
                .build();
    }

    @Bean(name = "camsJdbcTemplate")
    public JdbcTemplate camsJdbcTemplate(@Qualifier("camsDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
