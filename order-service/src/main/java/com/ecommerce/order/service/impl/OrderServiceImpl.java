package com.ecommerce.order.service.impl;

import com.ecommerce.order.client.InventoryServiceClient;
import com.ecommerce.order.dto.OrderItemRequest;
import com.ecommerce.order.dto.OrderItemResponse;
import com.ecommerce.order.dto.OrderRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.dto.OrderStatusUpdateRequest;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.exception.InvalidOrderStatusException;
import com.ecommerce.order.exception.ResourceNotFoundException;
import com.ecommerce.order.message.OrderProcessingMessage;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.service.OrderMessageProducer;
import com.ecommerce.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final InventoryServiceClient inventoryServiceClient;
    private final OrderMessageProducer messageProducer;

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public OrderResponse createOrder(OrderRequest request) {
        log.info("Creating order for customer: {} (async processing)", request.getCustomerId());

        // Validate inventory availability for all items (synchronous check for quick feedback)
        for (OrderItemRequest itemRequest : request.getOrderItems()) {
            boolean available = inventoryServiceClient.checkAvailability(
                itemRequest.getProductId(), itemRequest.getQuantity());
            
            if (!available) {
                throw new IllegalArgumentException(
                    String.format("Insufficient inventory for product: %s", itemRequest.getProductId()));
            }
        }

        try {
            // Create order with PENDING status (will be processed asynchronously)
            String orderNumber = generateOrderNumber();
            Order order = Order.builder()
                .orderNumber(orderNumber)
                .customerId(request.getCustomerId())
                .status(OrderStatus.PENDING)
                .build();

            BigDecimal totalAmount = BigDecimal.ZERO;
            List<OrderProcessingMessage.OrderItemMessage> orderItemMessages = new ArrayList<>();
            
            for (OrderItemRequest itemRequest : request.getOrderItems()) {
                // Fetch unitPrice from inventory service if not provided
                BigDecimal unitPrice = itemRequest.getUnitPrice();
                if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
                    log.info("Unit price not provided or invalid for product: {}, fetching from inventory service", 
                        itemRequest.getProductId());
                    try {
                        unitPrice = inventoryServiceClient.getUnitPrice(itemRequest.getProductId());
                        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
                            throw new IllegalArgumentException(
                                String.format("Unit price not found or invalid for product: %s", itemRequest.getProductId()));
                        }
                        log.info("Fetched unit price {} from inventory service for product: {}", 
                            unitPrice, itemRequest.getProductId());
                    } catch (Exception e) {
                        log.error("Failed to fetch unit price from inventory service for product: {}", 
                            itemRequest.getProductId(), e);
                        throw new IllegalArgumentException(
                            String.format("Failed to fetch unit price for product: %s. Error: %s", 
                                itemRequest.getProductId(), e.getMessage()), e);
                    }
                } else {
                    log.debug("Using provided unit price {} for product: {}", unitPrice, itemRequest.getProductId());
                }
                
                OrderItem orderItem = OrderItem.builder()
                    .productId(itemRequest.getProductId())
                    .quantity(itemRequest.getQuantity())
                    .unitPrice(unitPrice)
                    .build();
                orderItem.calculateTotalPrice();
                order.addOrderItem(orderItem);
                totalAmount = totalAmount.add(orderItem.getTotalPrice());
                
                // Build message for async processing
                orderItemMessages.add(OrderProcessingMessage.OrderItemMessage.builder()
                    .productId(itemRequest.getProductId())
                    .quantity(itemRequest.getQuantity())
                    .unitPrice(unitPrice)
                    .build());
            }

            order.setTotalAmount(totalAmount);
            Order savedOrder = orderRepository.save(order);

            // Publish order processing message to queue (async processing)
            OrderProcessingMessage processingMessage = OrderProcessingMessage.builder()
                .orderNumber(orderNumber)
                .customerId(request.getCustomerId())
                .orderItems(orderItemMessages)
                .totalAmount(totalAmount)
                .build();
            
            messageProducer.publishOrderProcessing(processingMessage);

            log.info("Order created with PENDING status, order number: {}. Processing asynchronously.", orderNumber);
            return mapToResponse(savedOrder);

        } catch (Exception e) {
            log.error("Error creating order: ", e);
            throw new RuntimeException("Failed to create order: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        log.info("Fetching order by ID: {}", id);
        Order order = orderRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + id));
        return mapToResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderByOrderNumber(String orderNumber) {
        log.info("Fetching order by order number: {}", orderNumber);
        Order order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found with order number: " + orderNumber));
        return mapToResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByCustomerId(String customerId) {
        log.info("Fetching orders for customer: {}", customerId);
        return orderRepository.findByCustomerId(customerId)
            .stream()
            .map(this::mapToResponse)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByStatus(OrderStatus status) {
        log.info("Fetching orders with status: {}", status);
        return orderRepository.findByStatus(status)
            .stream()
            .map(this::mapToResponse)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public OrderResponse updateOrderStatus(String orderNumber, OrderStatusUpdateRequest request) {
        log.info("Updating order status for order: {} to {}", orderNumber, request.getStatus());
        
        Order order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found with order number: " + orderNumber));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.getStatus();

        // Validate status transition
        if (!isValidStatusTransition(currentStatus, newStatus)) {
            throw new InvalidOrderStatusException(
                String.format("Invalid status transition from %s to %s", currentStatus, newStatus));
        }

        order.setStatus(newStatus);
        Order savedOrder = orderRepository.save(order);
        
        log.info("Order status updated successfully for order: {}", orderNumber);
        return mapToResponse(savedOrder);
    }

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public OrderResponse cancelOrder(String orderNumber) {
        log.info("Cancelling order: {}", orderNumber);
        
        Order order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found with order number: " + orderNumber));

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidOrderStatusException("Order is already cancelled");
        }

        if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.SHIPPED) {
            throw new InvalidOrderStatusException("Cannot cancel order that is already shipped or delivered");
        }

        // Release inventory if order was confirmed
        if (order.getStatus() == OrderStatus.CONFIRMED || order.getStatus() == OrderStatus.PENDING) {
            for (OrderItem orderItem : order.getOrderItems()) {
                inventoryServiceClient.releaseInventory(orderItem.getProductId(), orderItem.getQuantity());
            }
        }

        order.setStatus(OrderStatus.CANCELLED);
        Order savedOrder = orderRepository.save(order);
        
        log.info("Order cancelled successfully: {}", orderNumber);
        return mapToResponse(savedOrder);
    }

    private String generateOrderNumber() {
        return "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase() + 
               "-" + System.currentTimeMillis();
    }

    private boolean isValidStatusTransition(OrderStatus current, OrderStatus newStatus) {
        if (current == OrderStatus.CANCELLED) {
            return false; // Cannot change cancelled order
        }

        return switch (newStatus) {
            case PENDING -> current == OrderStatus.PENDING;
            case CONFIRMED -> current == OrderStatus.PENDING;
            case PROCESSING -> current == OrderStatus.CONFIRMED;
            case SHIPPED -> current == OrderStatus.PROCESSING;
            case DELIVERED -> current == OrderStatus.SHIPPED;
            case CANCELLED -> current != OrderStatus.DELIVERED && current != OrderStatus.SHIPPED;
        };
    }

    private void releaseReservedInventory(List<OrderItemRequest> orderItems, OrderItemRequest excludeItem) {
        for (OrderItemRequest item : orderItems) {
            if (excludeItem == null || !item.getProductId().equals(excludeItem.getProductId())) {
                try {
                    inventoryServiceClient.releaseInventory(item.getProductId(), item.getQuantity());
                } catch (Exception e) {
                    log.error("Error releasing inventory for product {}: {}", item.getProductId(), e.getMessage());
                }
            }
        }
    }

    private OrderResponse mapToResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getOrderItems().stream()
            .map(item -> OrderItemResponse.builder()
                .id(item.getId())
                .productId(item.getProductId())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .totalPrice(item.getTotalPrice())
                .build())
            .collect(Collectors.toList());

        return OrderResponse.builder()
            .id(order.getId())
            .orderNumber(order.getOrderNumber())
            .customerId(order.getCustomerId())
            .status(order.getStatus())
            .totalAmount(order.getTotalAmount())
            .createdAt(order.getCreatedAt())
            .updatedAt(order.getUpdatedAt())
            .orderItems(itemResponses)
            .build();
    }
}

