package com.ecommerce.inventory.service;

import com.ecommerce.inventory.dto.AddStockRequest;
import com.ecommerce.inventory.dto.InventoryRequest;
import com.ecommerce.inventory.dto.InventoryResponse;
import com.ecommerce.inventory.dto.ReserveInventoryRequest;
import com.ecommerce.inventory.dto.ReleaseInventoryRequest;

import java.util.List;

public interface InventoryService {

    InventoryResponse createOrUpdateInventory(InventoryRequest request);

    InventoryResponse getInventoryByProductId(String productId);

    List<InventoryResponse> getAllInventories();

    InventoryResponse reserveInventory(ReserveInventoryRequest request);

    InventoryResponse releaseInventory(ReleaseInventoryRequest request);

    InventoryResponse reduceInventory(String productId, Integer quantity);

    InventoryResponse addStock(AddStockRequest request);

    boolean checkAvailability(String productId, Integer quantity);
}

