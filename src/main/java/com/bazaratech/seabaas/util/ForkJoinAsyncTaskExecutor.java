package com.bazaratech.seabaas.util;

import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.concurrent.ForkJoinPool;

public class ForkJoinAsyncTaskExecutor implements AsyncTaskExecutor {

    private final ForkJoinPool forkJoinPool;

    public ForkJoinAsyncTaskExecutor(ForkJoinPool forkJoinPool) {
        this.forkJoinPool = forkJoinPool;
    }

    @Override
    public void execute(Runnable task) {
        SecurityContext context = SecurityContextHolder.getContext();
        forkJoinPool.execute(() -> {
            SecurityContextHolder.setContext(context);
            try {
                task.run();
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
    }

}