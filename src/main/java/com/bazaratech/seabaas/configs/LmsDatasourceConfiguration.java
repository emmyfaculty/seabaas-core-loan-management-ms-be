package com.bazaratech.seabaas.configs;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class LmsDatasourceConfiguration {

    @Bean
    @ConfigurationProperties("spring.datasource.lms")
    public DataSourceProperties lmsDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Primary
    @Bean(name = "lmsDataSource")
    @ConfigurationProperties("spring.datasource.lms.hikari")
    public DataSource lmsDataSource() {
        return lmsDataSourceProperties()
                .initializeDataSourceBuilder()
                .build();
    }

    @Bean(name = "lmsJdbcTemplate")
    public JdbcTemplate lmsJdbcTemplate(@Qualifier("lmsDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
