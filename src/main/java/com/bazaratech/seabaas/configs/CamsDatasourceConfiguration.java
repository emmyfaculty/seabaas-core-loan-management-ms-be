//package com.bazaratech.seabaas.configs;
//
//import com.zaxxer.hikari.HikariDataSource;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
//import org.springframework.boot.context.properties.ConfigurationProperties;
//import org.springframework.boot.orm.jpa.EntityManagerFactoryBuilder;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
//import javax.sql.DataSource;
//
//@Configuration(proxyBeanMethods = false)
//public class CamsDatasourceConfiguration {
//
//    @Qualifier("camsDataSource")
//    @Bean
//    @ConfigurationProperties("app.datasource.cams")
//    public DataSourceProperties camsDataSourceProperties() {
//        return new DataSourceProperties();
//    }
//
//    @Qualifier("camsDataSource")
//    @Bean
//    @ConfigurationProperties("app.datasource.cams.hikari")
//    public DataSource camsDataSource(@Qualifier("camsDataSourceProperties") DataSourceProperties camsDataSourceProperties) {
//        return camsDataSourceProperties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
//    }
//
//    @Bean
//    public LocalContainerEntityManagerFactoryBean camsOverdraftBalanceEntityManagerFactory(
//            @Qualifier("camsDataSource") DataSource camsDataSource,
//            EntityManagerFactoryBuilder builder) {
//        return builder
//                .dataSource(camsDataSource)
//                .packages("com.bazaratech.seabaas.model.cams")
//                .build();
//    }
//
//    @Bean
//    public JdbcTemplate camsJdbcTemplate(@Qualifier("camsDataSource") DataSource camsDataSource) {
//        return new JdbcTemplate(camsDataSource);
//    }
//
//}
