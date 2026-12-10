INSERT INTO inventory_items (item_id, name, available_quantity, reserved_quantity)
VALUES
    ('ITEM-LAPTOP-001', 'Laptop Pro 16', 10, 0),
    ('ITEM-PHONE-002', 'Smartphone X', 25, 0)
ON CONFLICT (item_id) DO NOTHING;
