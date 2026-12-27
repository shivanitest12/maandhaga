-- V813: the shop sells women's and men's wear. A category belongs to one of them; its products follow it.
ALTER TABLE categories ADD COLUMN audience VARCHAR(5) NOT NULL DEFAULT 'WOMEN';
ALTER TABLE categories ADD CONSTRAINT ck_categories_audience CHECK (audience IN ('WOMEN', 'MEN'));

INSERT INTO categories (name, slug, description, image_url, sort_order, active, show_on_home, audience)
SELECT v.name, v.slug, v.description, '/placeholders/category-' || v.slug || '.svg', v.sort_order, TRUE, TRUE, 'MEN'
FROM (VALUES
    ('Men''s Kurtas', 'mens-kurtas', 'Cotton and silk blend kurtas for every day and every occasion.', 110),
    ('Kurta Pyjama Sets', 'kurta-pyjama-sets', 'Matching kurta and pyjama sets, ready for festivals.', 120),
    ('Nehru Jackets', 'nehru-jackets', 'Sleeveless bandhgala jackets to layer over a kurta.', 130),
    ('Sherwanis', 'sherwanis', 'Sherwanis for weddings and receptions.', 140)
) AS v(name, slug, description, sort_order)
WHERE NOT EXISTS (SELECT 1 FROM categories c WHERE lower(c.slug) = v.slug);
