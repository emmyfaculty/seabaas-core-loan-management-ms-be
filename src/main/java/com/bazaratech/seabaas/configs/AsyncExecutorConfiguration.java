package com.bazaratech.seabaas.configs;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

@Configuration
@Slf4j
@EnableAsync
public class AsyncExecutorConfiguration {
    private final PropConfigs propConfigs;

    public AsyncExecutorConfiguration(PropConfigs propConfigs) {
        this.propConfigs = propConfigs;
    }

    /**
     * This allows safe propagation of the spring security context
     * @return
     */
    @Bean
    @Primary
    public DelegatingSecurityContextAsyncTaskExecutor asyncExecutor() {
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Runtime.getRuntime().availableProcessors());
        executor.setMaxPoolSize(Runtime.getRuntime().availableProcessors());
        executor.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }


    /**
     * We should have a dedicated async service for managing EOC activity
     * @return
     */
    @Bean
    public DelegatingSecurityContextAsyncTaskExecutor eodAsyncExecutor() {
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Runtime.getRuntime().availableProcessors());
        executor.setMaxPoolSize(Runtime.getRuntime().availableProcessors());
        executor.setThreadNamePrefix("EOD-Thread-Executor-");
        executor.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    @Bean(name = {"asyncTaskExecutor"})
    public ThreadPoolTaskExecutor asyncTaskExecutor() {
        log.debug("Creating Async Task Executor");
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Integer.parseInt(propConfigs.numberOfThreads));
        executor.setMaxPoolSize(Integer.parseInt(propConfigs.numberOfThreads));
        executor.setQueueCapacity(Integer.parseInt(propConfigs.configuredQueueSize));
        executor.setThreadNamePrefix("LoanManagementAsyncTask-");
        executor.initialize();
        return executor;
    }
}
