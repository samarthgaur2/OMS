package com.ecommerce.order.health;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryServiceHealthIndicator implements HealthIndicator {

    private final WebClient.Builder webClientBuilder;

    @Value("${inventory.service.url:http://localhost:8081}")
    private String inventoryServiceUrl;

    @Override
    public Health health() {
        try {
            // Check inventory service health endpoint directly
            WebClient webClient = webClientBuilder.baseUrl(inventoryServiceUrl).build();
            String healthStatus = webClient.get()
                .uri("/actuator/health")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(3))
                .block();

            if (healthStatus != null && healthStatus.contains("\"status\":\"UP\"")) {
                return Health.up()
                    .withDetail("service", "inventory-service")
                    .withDetail("url", inventoryServiceUrl)
                    .withDetail("status", "reachable and healthy")
                    .build();
            } else {
                return Health.down()
                    .withDetail("service", "inventory-service")
                    .withDetail("url", inventoryServiceUrl)
                    .withDetail("status", "reachable but unhealthy")
                    .build();
            }
        } catch (Exception e) {
            log.warn("Inventory service health check failed: {}", e.getMessage());
            return Health.down()
                .withDetail("service", "inventory-service")
                .withDetail("url", inventoryServiceUrl)
                .withDetail("status", "unreachable")
                .withDetail("error", e.getMessage())
                .build();
        }
    }
}

