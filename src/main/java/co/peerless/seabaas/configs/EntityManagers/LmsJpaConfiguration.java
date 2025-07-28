package co.peerless.seabaas.configs.EntityManagers;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.orm.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.Objects;

@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(basePackages = "co.peerless.seabaas.repository.lms", entityManagerFactoryRef = "LoanManagementEntityManagerFactory", transactionManagerRef = "LoanManagementTransactionManager")
public class LmsJpaConfiguration {

    @Primary
    @Bean
    public LocalContainerEntityManagerFactoryBean LoanManagementEntityManagerFactory(
            @Qualifier("lmsDataSource") DataSource dataSource,
            EntityManagerFactoryBuilder builder) {
        return builder
                .dataSource(dataSource)
                .packages("co.peerless.seabaas.model.lms")
                .build();
    }

    @Primary
    @Bean
    public PlatformTransactionManager LoanManagementTransactionManager(
            @Qualifier("LoanManagementEntityManagerFactory") LocalContainerEntityManagerFactoryBean LoanManagementEntityManagerFactory) {
        return new JpaTransactionManager(Objects.requireNonNull(LoanManagementEntityManagerFactory.getObject()));
    }
}
