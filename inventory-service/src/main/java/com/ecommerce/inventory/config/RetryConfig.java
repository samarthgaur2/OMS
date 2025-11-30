package com.ecommerce.inventory.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

@Configuration
@EnableRetry
public class RetryConfig {
    // Retry configuration is enabled via @EnableRetry
    // Retry behavior is configured via @Retryable annotations and application.yml
}

