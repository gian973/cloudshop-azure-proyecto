INSERT INTO categories (name, slug, description, image_url, active, display_order, created_at, updated_at)
VALUES ('Tecnología', 'tecnologia', 'Productos de demostración', NULL, TRUE, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO products (category_id, name, description, sku, price, stock, image_url, active, version, created_at, updated_at)
SELECT id, 'Auriculares de demostración', 'Producto ficticio para la demo', 'DEMO-AUR-001', 79.90, 30, NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM categories WHERE slug = 'tecnologia';

INSERT INTO products (category_id, name, description, sku, price, stock, image_url, active, version, created_at, updated_at)
SELECT id, 'Teclado de demostración', 'Producto ficticio para la demo', 'DEMO-TEC-001', 129.90, 20, NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM categories WHERE slug = 'tecnologia';
