INSERT INTO shipments (order_id, item_id, customer_id, shipping_address, status, updated_at)
VALUES
    ('ORD-SEED-000', 'ITEM-LAPTOP-001', 'CUST-1001', 'Dhaka, Bangladesh', 'SCHEDULED', CURRENT_TIMESTAMP)
ON CONFLICT (order_id) DO NOTHING;
