package com.ecommerce.inventory.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Configuration
public class RateLimitConfig {

    @Value("${rate-limit.inventory-operations.requests:50}")
    private int inventoryOperationsRequests;

    @Value("${rate-limit.inventory-operations.duration:60}")
    private int inventoryOperationsDuration;

    @Value("${rate-limit.general.requests:100}")
    private int generalRequests;

    @Value("${rate-limit.general.duration:60}")
    private int generalDuration;

    private final Map<String, Bucket> cache = new ConcurrentHashMap<>();

    @Bean
    public Map<String, Bucket> rateLimitBuckets() {
        return cache;
    }

    public Bucket resolveBucket(String key, String endpoint) {
        String bucketKey = key + ":" + endpoint;
        return cache.computeIfAbsent(bucketKey, k -> {
            if (endpoint.contains("/inventory/reserve") || 
                endpoint.contains("/inventory/reduce") || 
                endpoint.contains("/inventory/release")) {
                // Critical inventory operations - moderate limits
                return Bucket.builder()
                    .addLimit(Bandwidth.classic(inventoryOperationsRequests, 
                        Refill.intervally(inventoryOperationsRequests, Duration.ofSeconds(inventoryOperationsDuration))))
                    .build();
            } else {
                // General endpoints - more lenient limits
                return Bucket.builder()
                    .addLimit(Bandwidth.classic(generalRequests, 
                        Refill.intervally(generalRequests, Duration.ofSeconds(generalDuration))))
                    .build();
            }
        });
    }
}

