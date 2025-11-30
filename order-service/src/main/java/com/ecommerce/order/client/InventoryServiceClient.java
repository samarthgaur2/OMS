package com.ecommerce.order.client;

import com.ecommerce.order.dto.InventoryResponse;
import com.ecommerce.order.exception.InventoryServiceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryServiceClient {

    private final WebClient.Builder webClientBuilder;

    @Value("${inventory.service.url:http://localhost:8081}")
    private String inventoryServiceUrl;

    @Retryable(
        retryFor = {WebClientResponseException.class, RuntimeException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public boolean checkAvailability(String productId, Integer quantity) {
        try {
            log.debug("Checking inventory availability for product: {}, quantity: {}", productId, quantity);
            WebClient webClient = webClientBuilder.baseUrl(inventoryServiceUrl).build();
            Boolean available = webClient.get()
                .uri("/api/v1/inventory/check/{productId}?quantity={quantity}", productId, quantity)
                .retrieve()
                .bodyToMono(Boolean.class)
                .timeout(Duration.ofSeconds(5))
                .block();

            return Boolean.TRUE.equals(available);
        } catch (WebClientResponseException e) {
            log.warn("Error checking inventory availability for product {}: {}", productId, e.getMessage());
            throw e; // Re-throw to trigger retry
        } catch (Exception e) {
            log.warn("Unexpected error checking inventory availability: ", e);
            throw new RuntimeException("Unexpected error checking inventory availability", e);
        }
    }

    @Recover
    public boolean recoverCheckAvailability(Exception ex, String productId, Integer quantity) {
        log.error("All retry attempts exhausted for checkAvailability. Product: {}, Quantity: {}", productId, quantity);
        return false;
    }

    @Retryable(
        retryFor = {WebClientResponseException.class, RuntimeException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public boolean reserveInventory(String productId, Integer quantity) {
        try {
            log.debug("Reserving inventory for product: {}, quantity: {}", productId, quantity);
            WebClient webClient = webClientBuilder.baseUrl(inventoryServiceUrl).build();
            ReserveInventoryRequest request = new ReserveInventoryRequest(productId, quantity);
            
            webClient.post()
                .uri("/api/v1/inventory/reserve")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Void.class)
                .timeout(Duration.ofSeconds(5))
                .block();

            return true;
        } catch (WebClientResponseException e) {
            log.warn("Error reserving inventory for product {}: {}", productId, e.getMessage());
            throw e; // Re-throw to trigger retry
        } catch (Exception e) {
            log.warn("Unexpected error reserving inventory: ", e);
            throw new RuntimeException("Unexpected error reserving inventory", e);
        }
    }

    @Recover
    public boolean recoverReserveInventory(Exception ex, String productId, Integer quantity) {
        log.error("All retry attempts exhausted for reserveInventory. Product: {}, Quantity: {}", productId, quantity);
        return false;
    }

    @Retryable(
        retryFor = {WebClientResponseException.class, RuntimeException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public boolean reduceInventory(String productId, Integer quantity) {
        try {
            log.debug("Reducing inventory for product: {}, quantity: {}", productId, quantity);
            WebClient webClient = webClientBuilder.baseUrl(inventoryServiceUrl).build();
            
            webClient.post()
                .uri("/api/v1/inventory/reduce/{productId}?quantity={quantity}", productId, quantity)
                .retrieve()
                .bodyToMono(Void.class)
                .timeout(Duration.ofSeconds(5))
                .block();

            return true;
        } catch (WebClientResponseException e) {
            log.warn("Error reducing inventory for product {}: {}", productId, e.getMessage());
            throw e; // Re-throw to trigger retry
        } catch (Exception e) {
            log.warn("Unexpected error reducing inventory: ", e);
            throw new RuntimeException("Unexpected error reducing inventory", e);
        }
    }

    @Recover
    public boolean recoverReduceInventory(Exception ex, String productId, Integer quantity) {
        log.error("All retry attempts exhausted for reduceInventory. Product: {}, Quantity: {}", productId, quantity);
        return false;
    }

    @Retryable(
        retryFor = {WebClientResponseException.class, RuntimeException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public boolean releaseInventory(String productId, Integer quantity) {
        try {
            log.debug("Releasing inventory for product: {}, quantity: {}", productId, quantity);
            WebClient webClient = webClientBuilder.baseUrl(inventoryServiceUrl).build();
            ReleaseInventoryRequest request = new ReleaseInventoryRequest(productId, quantity);
            
            webClient.post()
                .uri("/api/v1/inventory/release")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Void.class)
                .timeout(Duration.ofSeconds(5))
                .block();

            return true;
        } catch (WebClientResponseException e) {
            log.warn("Error releasing inventory for product {}: {}", productId, e.getMessage());
            throw e; // Re-throw to trigger retry
        } catch (Exception e) {
            log.warn("Unexpected error releasing inventory: ", e);
            throw new RuntimeException("Unexpected error releasing inventory", e);
        }
    }

    @Recover
    public boolean recoverReleaseInventory(Exception ex, String productId, Integer quantity) {
        log.error("All retry attempts exhausted for releaseInventory. Product: {}, Quantity: {}", productId, quantity);
        return false;
    }

    @Retryable(
        retryFor = {WebClientResponseException.class, RuntimeException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public BigDecimal getUnitPrice(String productId) {
        try {
            log.debug("Fetching unit price for product: {}", productId);
            WebClient webClient = webClientBuilder.baseUrl(inventoryServiceUrl).build();
            InventoryResponse response = webClient.get()
                .uri("/api/v1/inventory/{productId}", productId)
                .retrieve()
                .bodyToMono(InventoryResponse.class)
                .timeout(Duration.ofSeconds(5))
                .block();

            if (response == null || response.getUnitPrice() == null) {
                throw new RuntimeException("Unit price not found for product: " + productId);
            }

            return response.getUnitPrice();
        } catch (WebClientResponseException e) {
            log.warn("Error fetching unit price for product {}: {}", productId, e.getMessage());
            throw e; // Re-throw to trigger retry
        } catch (Exception e) {
            log.warn("Unexpected error fetching unit price: ", e);
            throw new RuntimeException("Unexpected error fetching unit price for product: " + productId, e);
        }
    }

    @Recover
    public BigDecimal recoverGetUnitPrice(Exception ex, String productId) {
        log.error("All retry attempts exhausted for getUnitPrice. Product: {}", productId);
        throw new RuntimeException("Failed to fetch unit price for product: " + productId + " after retries", ex);
    }

    private record ReserveInventoryRequest(String productId, Integer quantity) {}
    private record ReleaseInventoryRequest(String productId, Integer quantity) {}
}

