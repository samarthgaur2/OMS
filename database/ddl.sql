-- ============================================
-- Order Management System (OMS) - DDL Scripts
-- ============================================

-- Database for Inventory Service
CREATE DATABASE IF NOT EXISTS oms_inventory;
USE oms_inventory;

-- Product Inventory Table
CREATE TABLE IF NOT EXISTS product_inventory (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id VARCHAR(255) NOT NULL UNIQUE, -- UNIQUE constraint automatically creates index
    quantity INT NOT NULL DEFAULT 0,
    reserved_quantity INT NOT NULL DEFAULT 0,
    unit_price DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
    -- Note: product_id UNIQUE constraint creates index automatically
    -- No additional indexes needed as product_id is the primary lookup key
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Note: If you have an existing database, run the migration script:
-- database/migration_add_unit_price.sql

-- Sample data for Inventory Service
INSERT INTO product_inventory (product_id, quantity, reserved_quantity, unit_price) VALUES
('PROD-001', 100, 0, 29.99),
('PROD-002', 50, 0, 49.99),
('PROD-003', 200, 0, 19.99),
('PROD-004', 75, 0, 79.99),
('PROD-005', 150, 0, 39.99)
ON DUPLICATE KEY UPDATE quantity = VALUES(quantity), unit_price = VALUES(unit_price);

-- ============================================

-- Database for Order Service
CREATE DATABASE IF NOT EXISTS oms_order;
USE oms_order;

-- Orders Table
CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_number VARCHAR(255) NOT NULL UNIQUE, -- UNIQUE constraint automatically creates index
    customer_id VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    total_amount DECIMAL(19, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    INDEX idx_order_status (status), -- For status-based queries
    INDEX idx_customer_id (customer_id), -- For customer-based queries
    INDEX idx_customer_status (customer_id, status) -- Composite index for findByCustomerIdAndStatus
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Order Items Table
CREATE TABLE IF NOT EXISTS order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id VARCHAR(255) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(19, 2) NOT NULL,
    total_price DECIMAL(19, 2) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    INDEX idx_order_id (order_id), -- Foreign key index for efficient joins
    INDEX idx_product_id (product_id), -- For product-based queries and analytics
    INDEX idx_order_product (order_id, product_id) -- Composite index for queries filtering by both
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

