INSERT INTO payment_accounts (customer_id, customer_name, balance)
VALUES
    ('CUST-1001', 'Alice Rahman', 5000.00),
    ('CUST-1002', 'Bob Karim', 2000.00)
ON CONFLICT (customer_id) DO NOTHING;
