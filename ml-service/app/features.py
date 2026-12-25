"""The single list of model features (names, order and valid ranges).

Order matters: the model input columns follow FEATURES exactly.
Must match docs/API_CONTRACT.md section 9.
"""

# (name, min, max) - all values are integers
FEATURE_RANGES = [
    ("user_age", 1, 120),
    ("user_caffeine_sensitivity", 0, 2),  # 0 = LOW, 1 = MEDIUM, 2 = HIGH
    ("user_sweetness", 1, 5),
    ("user_bitterness", 1, 5),
    ("user_acidity", 1, 5),
    ("user_milkiness", 1, 5),
    ("product_sweetness", 1, 5),
    ("product_bitterness", 1, 5),
    ("product_acidity", 1, 5),
    ("product_milkiness", 1, 5),
    ("product_caffeine_mg", 0, 1000),
    ("product_sugar_g", 0, 200),
    ("product_contains_lactose", 0, 1),
    ("past_orders_this_product", 0, 1000),
    ("past_orders_same_category", 0, 1000),
]

FEATURES = [name for name, _, _ in FEATURE_RANGES]
RANGES = {name: (low, high) for name, low, high in FEATURE_RANGES}
