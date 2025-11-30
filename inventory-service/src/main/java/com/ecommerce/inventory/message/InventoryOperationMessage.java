package com.ecommerce.inventory.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryOperationMessage {

    private String orderNumber;
    private String productId;
    private Integer quantity;
}

