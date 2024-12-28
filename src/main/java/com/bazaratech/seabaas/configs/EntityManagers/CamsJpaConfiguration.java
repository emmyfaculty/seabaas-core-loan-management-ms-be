//package com.bazaratech.seabaas.configs.EntityManagers;
//
//import java.util.Objects;
//
//import javax.sql.DataSource;
//
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.boot.orm.jpa.EntityManagerFactoryBuilder;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
//import org.springframework.orm.jpa.JpaTransactionManager;
//import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
//import org.springframework.transaction.PlatformTransactionManager;
//import org.springframework.transaction.annotation.EnableTransactionManagement;
//
//@Configuration
//@EnableTransactionManagement
//@EnableJpaRepositories(basePackages = "com.bazaratech.seabaas.repository.cams",
//    entityManagerFactoryRef = "camsOverdraftBalanceEntityManagerFactory",
//    transactionManagerRef = "camsOverdraftBalanceTransactionManager")
//public class CamsJpaConfiguration {
//
//    @Bean
//    public LocalContainerEntityManagerFactoryBean camsOverdraftBalanceEntityManagerFactory(
//            @Qualifier("camsDataSource") DataSource dataSource,
//            EntityManagerFactoryBuilder builder) {
//        return builder
//                .dataSource(dataSource)
//                .packages("com.bazaratech.seabaas.model.cams")
//                .build();
//    }
//
//    @Bean
//    public PlatformTransactionManager camsOverdraftBalanceTransactionManager(
//            @Qualifier("camsOverdraftBalanceEntityManagerFactory") LocalContainerEntityManagerFactoryBean camsOverdraftBalanceEntityManagerFactory) {
//        return new JpaTransactionManager(Objects.requireNonNull(camsOverdraftBalanceEntityManagerFactory.getObject()));
//    }
//}
