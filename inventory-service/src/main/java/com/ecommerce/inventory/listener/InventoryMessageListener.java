package com.ecommerce.inventory.listener;

import com.ecommerce.inventory.config.RabbitMQConfig;
import com.ecommerce.inventory.message.InventoryOperationMessage;
import com.ecommerce.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryMessageListener {

    private final InventoryService inventoryService;

    @RabbitListener(queues = RabbitMQConfig.INVENTORY_RESERVE_QUEUE)
    public void handleReserveInventory(InventoryOperationMessage message) {
        log.info("Received inventory reserve request for order: {}, product: {}, quantity: {}", 
            message.getOrderNumber(), message.getProductId(), message.getQuantity());
        try {
            inventoryService.reserveInventory(
                new com.ecommerce.inventory.dto.ReserveInventoryRequest(
                    message.getProductId(),
                    message.getQuantity()
                )
            );
            log.info("Successfully reserved inventory for order: {}, product: {}", 
                message.getOrderNumber(), message.getProductId());
        } catch (Exception e) {
            log.error("Failed to reserve inventory for order: {}, product: {}", 
                message.getOrderNumber(), message.getProductId(), e);
            // Message will be retried or sent to DLQ based on configuration
            throw e;
        }
    }

    @RabbitListener(queues = RabbitMQConfig.INVENTORY_REDUCE_QUEUE)
    public void handleReduceInventory(InventoryOperationMessage message) {
        log.info("Received inventory reduce request for order: {}, product: {}, quantity: {}", 
            message.getOrderNumber(), message.getProductId(), message.getQuantity());
        try {
            inventoryService.reduceInventory(message.getProductId(), message.getQuantity());
            log.info("Successfully reduced inventory for order: {}, product: {}", 
                message.getOrderNumber(), message.getProductId());
        } catch (Exception e) {
            log.error("Failed to reduce inventory for order: {}, product: {}", 
                message.getOrderNumber(), message.getProductId(), e);
            throw e;
        }
    }

    @RabbitListener(queues = RabbitMQConfig.INVENTORY_RELEASE_QUEUE)
    public void handleReleaseInventory(InventoryOperationMessage message) {
        log.info("Received inventory release request for order: {}, product: {}, quantity: {}", 
            message.getOrderNumber(), message.getProductId(), message.getQuantity());
        try {
            inventoryService.releaseInventory(
                new com.ecommerce.inventory.dto.ReleaseInventoryRequest(
                    message.getProductId(),
                    message.getQuantity()
                )
            );
            log.info("Successfully released inventory for order: {}, product: {}", 
                message.getOrderNumber(), message.getProductId());
        } catch (Exception e) {
            log.error("Failed to release inventory for order: {}, product: {}", 
                message.getOrderNumber(), message.getProductId(), e);
            throw e;
        }
    }
}

