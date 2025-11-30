package com.ecommerce.inventory.service.impl;

import com.ecommerce.inventory.dto.AddStockRequest;
import com.ecommerce.inventory.dto.InventoryRequest;
import com.ecommerce.inventory.dto.InventoryResponse;
import com.ecommerce.inventory.dto.ReserveInventoryRequest;
import com.ecommerce.inventory.dto.ReleaseInventoryRequest;
import com.ecommerce.inventory.entity.ProductInventory;
import com.ecommerce.inventory.exception.InsufficientInventoryException;
import com.ecommerce.inventory.exception.ResourceNotFoundException;
import com.ecommerce.inventory.repository.ProductInventoryRepository;
import com.ecommerce.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryServiceImpl implements InventoryService {

    private final ProductInventoryRepository productInventoryRepository;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryResponse createOrUpdateInventory(InventoryRequest request) {
        log.info("Creating or updating inventory for product: {}", request.getProductId());
        
        ProductInventory inventory = productInventoryRepository
            .findByProductId(request.getProductId())
            .map(existing -> {
                existing.setQuantity(request.getQuantity());
                existing.setUnitPrice(request.getUnitPrice());
                return existing;
            })
            .orElseGet(() -> ProductInventory.builder()
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .reservedQuantity(0)
                .unitPrice(request.getUnitPrice())
                .build());

        ProductInventory saved = productInventoryRepository.save(inventory);
        log.info("Inventory saved successfully for product: {}", request.getProductId());
        
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryResponse getInventoryByProductId(String productId) {
        log.info("Fetching inventory for product: {}", productId);
        
        ProductInventory inventory = productInventoryRepository
            .findByProductId(productId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Inventory not found for product: " + productId));

        return mapToResponse(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryResponse> getAllInventories() {
        log.info("Fetching all inventories");
        return productInventoryRepository.findAll()
            .stream()
            .map(this::mapToResponse)
            .collect(Collectors.toList());
    }

    @Override
    @Retryable(
        retryFor = {DataAccessException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 500, multiplier = 2)
    )
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public InventoryResponse reserveInventory(ReserveInventoryRequest request) {
        log.info("Reserving {} units for product: {}", request.getQuantity(), request.getProductId());
        
        ProductInventory inventory = productInventoryRepository
            .findByProductIdWithLock(request.getProductId())
            .orElseThrow(() -> new ResourceNotFoundException(
                "Inventory not found for product: " + request.getProductId()));

        Integer availableQuantity = inventory.getAvailableQuantity();
        if (availableQuantity < request.getQuantity()) {
            throw new InsufficientInventoryException(
                String.format("Insufficient inventory. Available: %d, Requested: %d",
                    availableQuantity, request.getQuantity()));
        }

        inventory.setReservedQuantity(inventory.getReservedQuantity() + request.getQuantity());
        ProductInventory saved = productInventoryRepository.save(inventory);
        log.info("Successfully reserved {} units for product: {}", request.getQuantity(), request.getProductId());
        
        return mapToResponse(saved);
    }

    @Recover
    public InventoryResponse recoverReserveInventory(DataAccessException ex, ReserveInventoryRequest request) {
        log.error("All retry attempts exhausted for reserveInventory. Product: {}, Quantity: {}", 
            request.getProductId(), request.getQuantity());
        throw new RuntimeException("Failed to reserve inventory after retries: " + ex.getMessage(), ex);
    }

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public InventoryResponse releaseInventory(ReleaseInventoryRequest request) {
        log.info("Releasing {} units for product: {}", request.getQuantity(), request.getProductId());
        
        ProductInventory inventory = productInventoryRepository
            .findByProductIdWithLock(request.getProductId())
            .orElseThrow(() -> new ResourceNotFoundException(
                "Inventory not found for product: " + request.getProductId()));

        if (inventory.getReservedQuantity() < request.getQuantity()) {
            throw new IllegalArgumentException(
                String.format("Cannot release more than reserved. Reserved: %d, Requested: %d",
                    inventory.getReservedQuantity(), request.getQuantity()));
        }

        inventory.setReservedQuantity(inventory.getReservedQuantity() - request.getQuantity());
        ProductInventory saved = productInventoryRepository.save(inventory);
        log.info("Successfully released {} units for product: {}", request.getQuantity(), request.getProductId());
        
        return mapToResponse(saved);
    }

    @Override
    @Retryable(
        retryFor = {DataAccessException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 500, multiplier = 2)
    )
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public InventoryResponse reduceInventory(String productId, Integer quantity) {
        log.info("Reducing {} units for product: {}", quantity, productId);
        
        ProductInventory inventory = productInventoryRepository
            .findByProductIdWithLock(productId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Inventory not found for product: " + productId));

        if (inventory.getReservedQuantity() < quantity) {
            throw new IllegalArgumentException(
                String.format("Cannot reduce more than reserved. Reserved: %d, Requested: %d",
                    inventory.getReservedQuantity(), quantity));
        }

        inventory.setQuantity(inventory.getQuantity() - quantity);
        inventory.setReservedQuantity(inventory.getReservedQuantity() - quantity);
        ProductInventory saved = productInventoryRepository.save(inventory);
        log.info("Successfully reduced {} units for product: {}", quantity, productId);
        
        return mapToResponse(saved);
    }

    @Recover
    public InventoryResponse recoverReduceInventory(DataAccessException ex, String productId, Integer quantity) {
        log.error("All retry attempts exhausted for reduceInventory. Product: {}, Quantity: {}", productId, quantity);
        throw new RuntimeException("Failed to reduce inventory after retries: " + ex.getMessage(), ex);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.READ_COMMITTED)
    public boolean checkAvailability(String productId, Integer quantity) {
        log.debug("Checking availability for product: {}, quantity: {}", productId, quantity);
        
        return productInventoryRepository
            .findByProductId(productId)
            .map(inventory -> inventory.getAvailableQuantity() >= quantity)
            .orElse(false);
    }

    @Override
    @Retryable(
        retryFor = {DataAccessException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 500, multiplier = 2)
    )
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public InventoryResponse addStock(AddStockRequest request) {
        log.info("Adding {} units to stock for product: {}", request.getQuantity(), request.getProductId());
        
        ProductInventory inventory = productInventoryRepository
            .findByProductIdWithLock(request.getProductId())
            .orElseThrow(() -> new ResourceNotFoundException(
                "Inventory not found for product: " + request.getProductId()));

        inventory.setQuantity(inventory.getQuantity() + request.getQuantity());
        ProductInventory saved = productInventoryRepository.save(inventory);
        
        log.info("Successfully added {} units to stock for product: {}. New quantity: {}", 
            request.getQuantity(), request.getProductId(), saved.getQuantity());
        
        return mapToResponse(saved);
    }

    @Recover
    public InventoryResponse recoverAddStock(DataAccessException ex, AddStockRequest request) {
        log.error("All retry attempts exhausted for addStock. Product: {}, Quantity: {}", 
            request.getProductId(), request.getQuantity());
        throw new RuntimeException("Failed to add stock after retries: " + ex.getMessage(), ex);
    }

    private InventoryResponse mapToResponse(ProductInventory inventory) {
        return InventoryResponse.builder()
            .id(inventory.getId())
            .productId(inventory.getProductId())
            .quantity(inventory.getQuantity())
            .reservedQuantity(inventory.getReservedQuantity())
            .availableQuantity(inventory.getAvailableQuantity())
            .unitPrice(inventory.getUnitPrice())
            .createdAt(inventory.getCreatedAt())
            .updatedAt(inventory.getUpdatedAt())
            .build();
    }
}

