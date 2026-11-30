package com.ledgerly.receipt;

import java.util.concurrent.Executor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
@EnableConfigurationProperties(ReceiptProperties.class)
public class AsyncConfig {

    public static final String RECEIPT_EXECUTOR = "receiptExecutor";

    /** Small bounded pool: a local model handles one or two images at a time anyway. */
    @Bean(name = RECEIPT_EXECUTOR)
    Executor receiptExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("receipt-");
        executor.initialize();
        return executor;
    }
}
