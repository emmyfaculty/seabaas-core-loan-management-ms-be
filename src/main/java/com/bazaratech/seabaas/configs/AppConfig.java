package com.bazaratech.seabaas.configs;

import jakarta.annotation.PreDestroy;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

@Configuration
public class AppConfig {

    @Autowired
    private AsyncTaskExecutor eodAsyncExecutor;

    @Bean
    public ModelMapper modelMapper() {
        return new ModelMapper();
    }

    @PreDestroy
    public void onShutdown() {

        if (eodAsyncExecutor instanceof ThreadPoolTaskExecutor) {
            ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) eodAsyncExecutor;
            executor.shutdown();

            try {
                if(!executor.getThreadPoolExecutor().awaitTermination(30, TimeUnit.MINUTES)) {
                    executor.getThreadPoolExecutor().shutdownNow(); // Forceful shutdown if necessary
                    if (!executor.getThreadPoolExecutor().awaitTermination(5, TimeUnit.MINUTES)) {
                        System.err.println("Executor did not terminate");
                    }
                }
            } catch (InterruptedException e) {
                {
                    // Handle interruption
                    Thread.currentThread().interrupt();
                }
            }
        }
    }
}
