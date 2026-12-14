package com.treasuryflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Background work: payment processing threads and the scheduled recovery job. */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {

    public static final String PAYMENT_EXECUTOR = "paymentExecutor";
    private static final int QUEUE_CAPACITY = 1_000;
    private static final int SHUTDOWN_WAIT_SECONDS = 10;

    @Bean(name = PAYMENT_EXECUTOR)
    public ThreadPoolTaskExecutor paymentExecutor(PaymentProcessingProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.processing().threads());
        executor.setMaxPoolSize(properties.processing().threads());
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setThreadNamePrefix("payment-");
        // Payments still queued at shutdown are picked up by the recovery job on the next start.
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(SHUTDOWN_WAIT_SECONDS);
        return executor;
    }
}
