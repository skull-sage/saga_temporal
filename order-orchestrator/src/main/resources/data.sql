INSERT INTO orders (order_id, workflow_id, item_id, customer_id, quantity, amount, shipping_address, status, failure_reason, created_at, updated_at)
VALUES
    ('ORD-SEED-000', 'order-saga-ORD-SEED-000', 'ITEM-LAPTOP-001', 'CUST-1001', 1, 1200.00, 'Dhaka, Bangladesh', 'COMPLETED', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (order_id) DO NOTHING;
