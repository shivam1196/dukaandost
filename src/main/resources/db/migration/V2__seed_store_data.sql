-- M0: fake store data for local development. All people, emails and phones are fictional.
-- Runs once (Flyway), so restarts never duplicate rows.

INSERT INTO customers (name, email, phone, city, created_at) VALUES
    ('Aarav Sharma', 'aarav.sharma@example.com', '+91-90000-00001', 'Delhi',     '2026-10-01 10:00:00+05:30'),
    ('Priya Nair',   'priya.nair@example.com',   '+91-90000-00002', 'Kochi',     '2026-10-04 12:30:00+05:30'),
    ('Rohan Mehta',  'rohan.mehta@example.com',  '+91-90000-00003', 'Mumbai',    '2026-10-09 18:15:00+05:30'),
    ('Ananya Iyer',  'ananya.iyer@example.com',  '+91-90000-00004', 'Bengaluru', '2026-10-15 09:45:00+05:30'),
    ('Kabir Singh',  'kabir.singh@example.com',  '+91-90000-00005', 'Jaipur',    '2026-10-20 20:05:00+05:30');

INSERT INTO products (sku, name, category, price, stock) VALUES
    ('DD-KUR-001', 'Cotton Kurta (Indigo)',        'Apparel',     1299.00,  50),
    ('DD-SNK-002', 'Canvas Sneakers',              'Footwear',    2499.00,  30),
    ('DD-GHE-003', 'A2 Desi Ghee 500ml',           'Food',         899.00, 100),
    ('DD-SKN-004', 'Vitamin C Face Serum 30ml',    'Skincare',     649.00,  80),
    ('DD-TEA-005', 'Assam Masala Chai 250g',       'Food',         349.00, 120),
    ('DD-BAG-006', 'Handwoven Jute Tote Bag',      'Accessories',  599.00,  40),
    ('DD-MUG-007', 'Blue Pottery Coffee Mug',      'Home',         449.00,  60),
    ('DD-SAR-008', 'Banarasi Silk Saree',          'Apparel',     7999.00,  10),
    ('DD-OIL-009', 'Cold Pressed Coconut Oil 1L',  'Food',         499.00,  90),
    ('DD-CND-010', 'Sandalwood Soy Candle',        'Home',         799.00,  25);

-- amount = product price * quantity. Rows are inserted in "seq" order so order ids are 1..20.
-- Mix: 6 DELIVERED, 3 CANCELLED, 5 SHIPPED, 6 PLACED.
INSERT INTO orders (customer_id, product_id, quantity, amount, status, created_at, updated_at)
SELECT v.customer_id, v.product_id, v.quantity, p.price * v.quantity, v.status, v.created_at, v.created_at
FROM (VALUES
    ( 1, 1,  2, 1, 'DELIVERED', TIMESTAMPTZ '2026-11-02 10:15:00+05:30'),
    ( 2, 2,  4, 2, 'DELIVERED', TIMESTAMPTZ '2026-11-05 14:30:00+05:30'),
    ( 3, 3,  8, 1, 'DELIVERED', TIMESTAMPTZ '2026-11-08 19:45:00+05:30'),
    ( 4, 4,  3, 3, 'DELIVERED', TIMESTAMPTZ '2026-11-12 09:20:00+05:30'),
    ( 5, 5,  1, 2, 'CANCELLED', TIMESTAMPTZ '2026-11-14 16:10:00+05:30'),
    ( 6, 1,  5, 4, 'DELIVERED', TIMESTAMPTZ '2026-11-18 11:05:00+05:30'),
    ( 7, 2,  7, 2, 'DELIVERED', TIMESTAMPTZ '2026-11-21 20:40:00+05:30'),
    ( 8, 3,  9, 1, 'CANCELLED', TIMESTAMPTZ '2026-11-24 13:25:00+05:30'),
    ( 9, 4,  6, 1, 'SHIPPED',   TIMESTAMPTZ '2026-12-01 10:00:00+05:30'),
    (10, 5, 10, 2, 'SHIPPED',   TIMESTAMPTZ '2026-12-03 18:35:00+05:30'),
    (11, 1,  4, 1, 'SHIPPED',   TIMESTAMPTZ '2026-12-05 08:50:00+05:30'),
    (12, 2,  1, 1, 'SHIPPED',   TIMESTAMPTZ '2026-12-06 15:15:00+05:30'),
    (13, 3,  2, 1, 'SHIPPED',   TIMESTAMPTZ '2026-12-07 21:05:00+05:30'),
    (14, 4,  8, 1, 'CANCELLED', TIMESTAMPTZ '2026-12-08 12:30:00+05:30'),
    (15, 5,  3, 2, 'PLACED',    TIMESTAMPTZ '2026-12-10 09:45:00+05:30'),
    (16, 1,  7, 3, 'PLACED',    TIMESTAMPTZ '2026-12-11 17:20:00+05:30'),
    (17, 2,  9, 2, 'PLACED',    TIMESTAMPTZ '2026-12-12 11:55:00+05:30'),
    (18, 3,  5, 5, 'PLACED',    TIMESTAMPTZ '2026-12-12 22:10:00+05:30'),
    (19, 4, 10, 1, 'PLACED',    TIMESTAMPTZ '2026-12-13 10:40:00+05:30'),
    (20, 5,  6, 2, 'PLACED',    TIMESTAMPTZ '2026-12-13 19:05:00+05:30')
) AS v(seq, customer_id, product_id, quantity, status, created_at)
JOIN products p ON p.id = v.product_id
ORDER BY v.seq;
