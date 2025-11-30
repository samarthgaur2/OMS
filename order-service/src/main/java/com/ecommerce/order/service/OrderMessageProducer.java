package com.ecommerce.order.service;

import com.ecommerce.order.config.RabbitMQConfig;
import com.ecommerce.order.message.InventoryOperationMessage;
import com.ecommerce.order.message.OrderProcessingMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderMessageProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publishOrderProcessing(OrderProcessingMessage message) {
        log.info("Publishing order processing message for order: {}", message.getOrderNumber());
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.ORDER_PROCESSING_EXCHANGE,
            RabbitMQConfig.ORDER_PROCESSING_ROUTING_KEY,
            message
        );
        log.info("Order processing message published successfully for order: {}", message.getOrderNumber());
    }

    public void publishInventoryReserve(InventoryOperationMessage message) {
        log.debug("Publishing inventory reserve message for order: {}, product: {}", 
            message.getOrderNumber(), message.getProductId());
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.INVENTORY_RESERVE_EXCHANGE,
            RabbitMQConfig.INVENTORY_RESERVE_ROUTING_KEY,
            message
        );
    }

    public void publishInventoryReduce(InventoryOperationMessage message) {
        log.debug("Publishing inventory reduce message for order: {}, product: {}", 
            message.getOrderNumber(), message.getProductId());
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.INVENTORY_REDUCE_EXCHANGE,
            RabbitMQConfig.INVENTORY_REDUCE_ROUTING_KEY,
            message
        );
    }

    public void publishInventoryRelease(InventoryOperationMessage message) {
        log.debug("Publishing inventory release message for order: {}, product: {}", 
            message.getOrderNumber(), message.getProductId());
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.INVENTORY_RELEASE_EXCHANGE,
            RabbitMQConfig.INVENTORY_RELEASE_ROUTING_KEY,
            message
        );
    }
}

