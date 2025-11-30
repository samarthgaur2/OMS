package com.ecommerce.order.listener;

import com.ecommerce.order.config.RabbitMQConfig;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.message.InventoryOperationMessage;
import com.ecommerce.order.message.OrderProcessingMessage;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.service.OrderMessageProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderProcessingListener {

    private final OrderRepository orderRepository;
    private final OrderMessageProducer messageProducer;

    @RabbitListener(queues = RabbitMQConfig.ORDER_PROCESSING_QUEUE)
    @Transactional
    public void processOrder(OrderProcessingMessage message) {
        log.info("Processing order asynchronously: {}", message.getOrderNumber());
        
        try {
            Order order = orderRepository.findByOrderNumber(message.getOrderNumber())
                .orElseThrow(() -> new RuntimeException("Order not found: " + message.getOrderNumber()));

            if (order.getStatus() != OrderStatus.PENDING) {
                log.warn("Order {} is not in PENDING status, current status: {}", 
                    message.getOrderNumber(), order.getStatus());
                return;
            }

            // Step 1: Reserve inventory for all items
            log.info("Reserving inventory for order: {}", message.getOrderNumber());
            List<InventoryOperationMessage> reserveMessages = new ArrayList<>();
            for (OrderProcessingMessage.OrderItemMessage item : message.getOrderItems()) {
                InventoryOperationMessage reserveMsg = InventoryOperationMessage.builder()
                    .orderNumber(message.getOrderNumber())
                    .productId(item.getProductId())
                    .quantity(item.getQuantity())
                    .build();
                messageProducer.publishInventoryReserve(reserveMsg);
                reserveMessages.add(reserveMsg);
            }

            // Wait a bit for reservations to complete (in production, use better coordination)
            // For now, we'll assume reservations succeed and proceed
            // In a real system, you'd use request-reply pattern or event sourcing
            
            // Step 2: Update order status to CONFIRMED
            order.setStatus(OrderStatus.CONFIRMED);
            orderRepository.save(order);
            log.info("Order {} status updated to CONFIRMED", message.getOrderNumber());

            // Step 3: Reduce inventory (after confirmation)
            log.info("Reducing inventory for order: {}", message.getOrderNumber());
            for (OrderProcessingMessage.OrderItemMessage item : message.getOrderItems()) {
                InventoryOperationMessage reduceMsg = InventoryOperationMessage.builder()
                    .orderNumber(message.getOrderNumber())
                    .productId(item.getProductId())
                    .quantity(item.getQuantity())
                    .build();
                messageProducer.publishInventoryReduce(reduceMsg);
            }

            log.info("Order {} processed successfully", message.getOrderNumber());

        } catch (Exception e) {
            log.error("Error processing order: {}", message.getOrderNumber(), e);
            // Update order status to failed or handle error appropriately
            try {
                orderRepository.findByOrderNumber(message.getOrderNumber())
                    .ifPresent(order -> {
                        order.setStatus(OrderStatus.CANCELLED);
                        orderRepository.save(order);
                        
                        // Release any reserved inventory
                        for (OrderProcessingMessage.OrderItemMessage item : message.getOrderItems()) {
                            InventoryOperationMessage releaseMsg = InventoryOperationMessage.builder()
                                .orderNumber(message.getOrderNumber())
                                .productId(item.getProductId())
                                .quantity(item.getQuantity())
                                .build();
                            messageProducer.publishInventoryRelease(releaseMsg);
                        }
                    });
            } catch (Exception ex) {
                log.error("Error handling failed order: {}", message.getOrderNumber(), ex);
            }
            throw e; // Re-throw to trigger retry or DLQ
        }
    }
}

