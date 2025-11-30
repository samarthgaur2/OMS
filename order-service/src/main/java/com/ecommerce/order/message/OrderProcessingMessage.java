package com.ecommerce.order.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderProcessingMessage {

    private String orderNumber;
    private String customerId;
    private List<OrderItemMessage> orderItems;
    private BigDecimal totalAmount;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OrderItemMessage {
        private String productId;
        private Integer quantity;
        private BigDecimal unitPrice;
    }
}

