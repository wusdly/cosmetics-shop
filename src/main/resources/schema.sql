CREATE TABLE IF NOT EXISTS brands (
    id TEXT PRIMARY KEY CHECK (btrim(id) <> ''),
    name TEXT NOT NULL CHECK (btrim(name) <> '')
);

CREATE TABLE IF NOT EXISTS categories (
    id TEXT PRIMARY KEY CHECK (btrim(id) <> ''),
    name TEXT NOT NULL CHECK (btrim(name) <> '')
);

CREATE TABLE IF NOT EXISTS products (
    sku TEXT PRIMARY KEY CHECK (btrim(sku) <> ''),
    name TEXT NOT NULL CHECK (btrim(name) <> ''),
    brand_id TEXT NOT NULL REFERENCES brands (id) ON DELETE RESTRICT,
    category_id TEXT NOT NULL REFERENCES categories (id) ON DELETE RESTRICT,
    price NUMERIC NOT NULL CHECK (price > 0 AND price < 'Infinity'::numeric AND scale(price) <= 2),
    stock INTEGER NOT NULL CHECK (stock >= 0),
    minimum_stock INTEGER NOT NULL CHECK (minimum_stock >= 0),
    archived BOOLEAN NOT NULL
);

CREATE TABLE IF NOT EXISTS stock_movements (
    id UUID PRIMARY KEY,
    product_sku TEXT NOT NULL REFERENCES products (sku) ON DELETE RESTRICT,
    type TEXT NOT NULL CHECK (type IN ('SALE', 'RESTOCK')),
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    stock_before INTEGER NOT NULL CHECK (stock_before >= 0),
    stock_after INTEGER NOT NULL CHECK (stock_after >= 0),
    occurred_at TIMESTAMPTZ NOT NULL,
    CHECK (
        (type = 'SALE' AND stock_before - stock_after = quantity)
        OR (type = 'RESTOCK' AND stock_after - stock_before = quantity)
    )
);

CREATE INDEX IF NOT EXISTS products_brand_id_idx ON products (brand_id);
CREATE INDEX IF NOT EXISTS products_category_id_idx ON products (category_id);
CREATE INDEX IF NOT EXISTS stock_movements_product_sku_idx ON stock_movements (product_sku);
