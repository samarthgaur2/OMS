package com.ecommerce.inventory.controller;

import com.ecommerce.inventory.dto.AddStockRequest;
import com.ecommerce.inventory.dto.InventoryRequest;
import com.ecommerce.inventory.dto.InventoryResponse;
import com.ecommerce.inventory.dto.ReserveInventoryRequest;
import com.ecommerce.inventory.dto.ReleaseInventoryRequest;
import com.ecommerce.inventory.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
@Tag(name = "Inventory Management", description = "APIs for managing product inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    @PostMapping
    @Operation(summary = "Create or update inventory", description = "Creates a new inventory entry or updates existing one")
    public ResponseEntity<InventoryResponse> createOrUpdateInventory(
            @Valid @RequestBody InventoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(inventoryService.createOrUpdateInventory(request));
    }

    @GetMapping("/{productId}")
    @Operation(summary = "Get inventory by product ID", description = "Retrieves inventory information for a specific product")
    public ResponseEntity<InventoryResponse> getInventoryByProductId(@PathVariable String productId) {
        return ResponseEntity.ok(inventoryService.getInventoryByProductId(productId));
    }

    @GetMapping
    @Operation(summary = "Get all inventories", description = "Retrieves all inventory entries")
    public ResponseEntity<List<InventoryResponse>> getAllInventories() {
        return ResponseEntity.ok(inventoryService.getAllInventories());
    }

    @PostMapping("/reserve")
    @Operation(summary = "Reserve inventory", description = "Reserves a specific quantity of inventory for a product")
    public ResponseEntity<InventoryResponse> reserveInventory(
            @Valid @RequestBody ReserveInventoryRequest request) {
        return ResponseEntity.ok(inventoryService.reserveInventory(request));
    }

    @PostMapping("/release")
    @Operation(summary = "Release inventory", description = "Releases previously reserved inventory")
    public ResponseEntity<InventoryResponse> releaseInventory(
            @Valid @RequestBody ReleaseInventoryRequest request) {
        return ResponseEntity.ok(inventoryService.releaseInventory(request));
    }

    @PostMapping("/reduce/{productId}")
    @Operation(summary = "Reduce inventory", description = "Reduces inventory quantity (used after order confirmation)")
    public ResponseEntity<InventoryResponse> reduceInventory(
            @PathVariable String productId,
            @RequestParam Integer quantity) {
        return ResponseEntity.ok(inventoryService.reduceInventory(productId, quantity));
    }

    @GetMapping("/check/{productId}")
    @Operation(summary = "Check availability", description = "Checks if sufficient inventory is available")
    public ResponseEntity<Boolean> checkAvailability(
            @PathVariable String productId,
            @RequestParam Integer quantity) {
        return ResponseEntity.ok(inventoryService.checkAvailability(productId, quantity));
    }

    @PostMapping("/add-stock")
    @Operation(summary = "Add stock to inventory", description = "Adds additional quantity to existing inventory for a product")
    public ResponseEntity<InventoryResponse> addStock(
            @Valid @RequestBody AddStockRequest request) {
        return ResponseEntity.ok(inventoryService.addStock(request));
    }
}

