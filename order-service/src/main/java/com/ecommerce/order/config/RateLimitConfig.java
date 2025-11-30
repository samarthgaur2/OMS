package com.ecommerce.order.config;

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

    @Value("${rate-limit.order-creation.requests:10}")
    private int orderCreationRequests;

    @Value("${rate-limit.order-creation.duration:60}")
    private int orderCreationDuration;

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
            if (endpoint.contains("/orders") && endpoint.contains("POST")) {
                // Order creation endpoint - stricter limits
                return Bucket.builder()
                    .addLimit(Bandwidth.classic(orderCreationRequests, 
                        Refill.intervally(orderCreationRequests, Duration.ofSeconds(orderCreationDuration))))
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

