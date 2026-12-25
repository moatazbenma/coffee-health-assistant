"""Generate synthetic training data -> data/synthetic.csv.

The data is SYNTHETIC (made up with a fixed seed), not real customer data.

Each row = one random user x one random product, with the 15 FEATURES and a label `liked`.

Label formula:
    mismatch = sum over (sweetness, bitterness, acidity, milkiness) of |user_pref - product_value|   (0..16)
    z = -0.6 * (mismatch - 6)
        + 0.8 * past_orders_this_product
        + 0.3 * past_orders_same_category
        - 0.5 * user_caffeine_sensitivity * product_caffeine_mg / 100
        + noise,  noise ~ Normal(0, 1)
    p = 1 / (1 + exp(-z))          (logistic)
    liked = 1 if p > 0.5 else 0    (same as z > 0)

So: a good flavor match and past orders make "liked" more likely; high caffeine is a mild
penalty for sensitive users; the noise makes the label not perfectly predictable.
"""
import os

import numpy as np

from app.features import FEATURES

SEED = 42
N_ROWS = 5000
OUT_PATH = os.path.join(os.path.dirname(__file__), "data", "synthetic.csv")


def generate(n_rows=N_ROWS, seed=SEED):
    rng = np.random.default_rng(seed)
    cols = {
        "user_age": rng.integers(16, 66, n_rows),
        "user_caffeine_sensitivity": rng.integers(0, 3, n_rows),
        "user_sweetness": rng.integers(1, 6, n_rows),
        "user_bitterness": rng.integers(1, 6, n_rows),
        "user_acidity": rng.integers(1, 6, n_rows),
        "user_milkiness": rng.integers(1, 6, n_rows),
        "product_sweetness": rng.integers(1, 6, n_rows),
        "product_bitterness": rng.integers(1, 6, n_rows),
        "product_acidity": rng.integers(1, 6, n_rows),
        "product_milkiness": rng.integers(1, 6, n_rows),
        "product_caffeine_mg": rng.integers(0, 251, n_rows),
        "product_sugar_g": rng.integers(0, 41, n_rows),
        "product_contains_lactose": rng.integers(0, 2, n_rows),
    }
    # Past orders: mostly 0. Same category includes this product, so it is never smaller.
    this_product = rng.poisson(0.4, n_rows)
    cols["past_orders_this_product"] = this_product
    cols["past_orders_same_category"] = this_product + rng.poisson(0.8, n_rows)

    mismatch = sum(
        np.abs(cols[f"user_{f}"] - cols[f"product_{f}"])
        for f in ("sweetness", "bitterness", "acidity", "milkiness")
    )
    z = (
        -0.6 * (mismatch - 6)
        + 0.8 * cols["past_orders_this_product"]
        + 0.3 * cols["past_orders_same_category"]
        - 0.5 * cols["user_caffeine_sensitivity"] * cols["product_caffeine_mg"] / 100
        + rng.normal(0, 1, n_rows)
    )
    p = 1 / (1 + np.exp(-z))
    liked = (p > 0.5).astype(int)

    X = np.column_stack([cols[name] for name in FEATURES]).astype(int)
    return X, liked


def main():
    X, y = generate()
    os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)
    header = ",".join(FEATURES + ["liked"])
    np.savetxt(OUT_PATH, np.column_stack([X, y]), fmt="%d", delimiter=",", header=header, comments="")
    print(f"Wrote {len(y)} rows to {OUT_PATH}; liked rate = {y.mean():.3f}")


if __name__ == "__main__":
    main()
