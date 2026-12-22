INSERT INTO categories (id, name) VALUES
    ('beverages', 'Beverages'),
    ('bakery', 'Bakery');

INSERT INTO menu_items (id, category_id, name, price_minor, currency, available_stock, available) VALUES
    ('cappuccino', 'beverages', 'Cappuccino', 450, 'USD', 10, TRUE),
    ('croissant', 'bakery', 'Croissant', 350, 'USD', 8, TRUE),
    ('cookie', 'bakery', 'Cookie', 250, 'USD', 12, TRUE);

INSERT INTO combo_offers (id, name, first_item_id, second_item_id, bundle_price_minor, active) VALUES
    ('coffee-pastry', 'Coffee and pastry', 'cappuccino', 'croissant', 700, TRUE);
