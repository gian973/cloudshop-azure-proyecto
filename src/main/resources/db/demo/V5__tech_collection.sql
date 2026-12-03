-- Illustrative demo collection only; production migration location excludes this file.
INSERT INTO categories (name, slug, description, active, display_order, created_at, updated_at)
VALUES ('Audio', 'audio', 'Tu música, a tu manera', TRUE, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
       ('Escritorio', 'escritorio', 'Un espacio que inspira', TRUE, 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
       ('Accesorios', 'accesorios', 'Detalles que conectan', TRUE, 4, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

UPDATE products SET name = 'Auriculares Studio Wireless',
    description = 'Tu pausa favorita del día. Auriculares de ejemplo para acompañar tus sesiones de música, trabajo y creatividad. Las imágenes son ilustrativas; este producto pertenece al catálogo de demostración.',
    image_url = '/shop/images/headphones.svg', category_id = (SELECT id FROM categories WHERE slug = 'audio')
WHERE sku = 'DEMO-AUR-001';
UPDATE products SET name = 'Teclado Compact Air',
    description = 'Dale espacio a tus ideas. Un teclado de ejemplo con un diseño compacto para un escritorio más despejado. Producto de demostración con imagen ilustrativa.',
    image_url = '/shop/images/keyboard.svg', category_id = (SELECT id FROM categories WHERE slug = 'escritorio')
WHERE sku = 'DEMO-TEC-001';

INSERT INTO products (category_id, name, description, sku, price, stock, image_url, active, version, created_at, updated_at)
SELECT id, 'Mouse Everyday', 'Un esencial para tu espacio de trabajo. Producto del catálogo de demostración; imagen ilustrativa.', 'DEMO-MOU-001', 89.90, 24, '/shop/images/mouse.svg', TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM categories WHERE slug = 'accesorios';
INSERT INTO products (category_id, name, description, sku, price, stock, image_url, active, version, created_at, updated_at)
SELECT id, 'Parlante Sound Mini', 'Ponle música a tus momentos. Un parlante de ejemplo para completar tu selección de audio. Producto de demostración; imagen ilustrativa.', 'DEMO-PAR-001', 219.90, 12, '/shop/images/speaker.svg', TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM categories WHERE slug = 'audio';
INSERT INTO products (category_id, name, description, sku, price, stock, image_url, active, version, created_at, updated_at)
SELECT id, 'Audífonos Pocket Buds', 'Tu música cabe en el bolsillo. Audífonos de ejemplo con estuche compacto. Producto de demostración; imagen ilustrativa.', 'DEMO-BUD-001', 99.90, 18, '/shop/images/earbuds.svg', TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM categories WHERE slug = 'audio';
INSERT INTO products (category_id, name, description, sku, price, stock, image_url, active, version, created_at, updated_at)
SELECT id, 'Soporte Desk Rise', 'Un nuevo punto de vista para tu escritorio. Soporte de ejemplo para tu portátil. Producto de demostración; imagen ilustrativa.', 'DEMO-SOP-001', 149.90, 0, '/shop/images/stand.svg', TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM categories WHERE slug = 'escritorio';
