ALTER TABLE customer_orders ADD COLUMN coupon_code VARCHAR(50);
ALTER TABLE customer_orders ADD COLUMN discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00;
