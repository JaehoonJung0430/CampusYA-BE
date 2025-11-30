package com.campusya.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "aiTaskExecutor")
    public Executor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);  // 평소 대기 스레드
        executor.setMaxPoolSize(20);  // 최대 스레드 (몰릴 때)
        executor.setQueueCapacity(50); // 대기열
        executor.setThreadNamePrefix("AI-Thread-");
        executor.initialize();
        return executor;
    }
}