package com.bazaratech.seabaas.configs;

import com.bazaratech.seabaas.util.ForkJoinAsyncTaskExecutor;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ForkJoinPool;

@Configuration
@Slf4j
@EnableAsync
public class AsyncExecutorConfiguration  implements AsyncConfigurer {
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
    public AsyncTaskExecutor asyncTaskExecutor() {
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Runtime.getRuntime().availableProcessors());
        executor.setMaxPoolSize(Runtime.getRuntime().availableProcessors() * Integer.parseInt(propConfigs.getNumberOfThreads()));

        executor.setThreadNamePrefix("LoanManagement-Default-Executor-");

        executor.initialize();

        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    @Bean(name = "eodAsyncExecutor")
    public AsyncTaskExecutor eodAsyncExecutor() {

        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Runtime.getRuntime().availableProcessors() * 2);
        executor.setMaxPoolSize(Runtime.getRuntime().availableProcessors() * Integer.parseInt(propConfigs.getNumberOfThreads()));
        executor.setThreadNamePrefix("EOD-Thread-Executor-");
        executor.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }



    @Bean(name = "alternateAsyncExecutor")
    public AsyncTaskExecutor alternateAsyncExecutor() {

        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Runtime.getRuntime().availableProcessors());
        executor.setMaxPoolSize(Runtime.getRuntime().availableProcessors() * Integer.parseInt(propConfigs.getNumberOfThreads()));
        executor.setThreadNamePrefix("Alternate-Executor-");
        executor.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    @Bean(name = "notificationTaskExecutor")
    public AsyncTaskExecutor notificationTaskExecutor() {
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);
        log.debug("Creating Async Task Executor with security context propagation");

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int poolSize = Runtime.getRuntime().availableProcessors();
        executor.setCorePoolSize(poolSize);
        //executor.setMaxPoolSize(Runtime.getRuntime().availableProcessors() * Integer.parseInt(propConfigs.getNumberOfThreads()));

        executor.setThreadNamePrefix("LoanManagementAsyncTask-");
        executor.initialize();

        return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }

    public Executor getAsyncExecutor() {
        return asyncTaskExecutor();
    }


    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return new LoanAsyncExceptionHandler();
    }
}
