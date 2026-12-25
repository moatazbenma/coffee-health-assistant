-- 12 seed products. Flavor values are 1..5. Prices in IDR.
-- 2 decaf, 7 lactose-free, 3 high-sugar (> 20 g), all 5 categories.
INSERT INTO products (name, description, category, price_idr, caffeine_mg, sugar_g, contains_lactose,
                      sweetness, bitterness, acidity, milkiness, available) VALUES
('Espresso', 'A single strong shot of espresso', 'ESPRESSO', 18000, 64, 0, FALSE, 1, 5, 3, 1, TRUE),
('Americano', 'Espresso with hot water', 'ESPRESSO', 22000, 128, 0, FALSE, 1, 4, 3, 1, TRUE),
('Decaf Americano', 'Decaffeinated espresso with hot water', 'ESPRESSO', 24000, 3, 0, FALSE, 1, 3, 3, 1, TRUE),
('Caffe Latte', 'Espresso with steamed milk', 'MILK_COFFEE', 32000, 128, 8, TRUE, 3, 2, 2, 5, TRUE),
('Caramel Macchiato', 'Steamed milk, espresso and caramel sauce', 'MILK_COFFEE', 38000, 128, 28, TRUE, 5, 2, 1, 4, TRUE),
('Decaf Oat Latte', 'Decaffeinated espresso with steamed oat milk', 'MILK_COFFEE', 36000, 3, 7, FALSE, 3, 2, 2, 5, TRUE),
('Iced Oat Latte', 'Espresso with cold oat milk over ice', 'COLD_COFFEE', 35000, 128, 9, FALSE, 3, 2, 2, 5, TRUE),
('Cold Brew', 'Coffee steeped cold for 18 hours', 'COLD_COFFEE', 30000, 200, 0, FALSE, 1, 3, 4, 1, TRUE),
('Es Kopi Susu Gula Aren', 'Iced coffee with fresh milk and palm sugar', 'COLD_COFFEE', 28000, 120, 25, TRUE, 5, 2, 1, 4, TRUE),
('Matcha Latte', 'Japanese green tea with steamed milk', 'TEA', 33000, 70, 15, TRUE, 3, 2, 1, 4, TRUE),
('Iced Lemon Tea', 'Black tea with lemon over ice', 'TEA', 22000, 25, 18, FALSE, 3, 1, 4, 1, TRUE),
('Hot Chocolate', 'Rich cocoa with steamed milk', 'NON_COFFEE', 30000, 10, 30, TRUE, 5, 2, 1, 4, TRUE);
