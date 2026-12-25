"""A tiny standard scaler, shared by train.py and the API.

params = {"features": [...], "mean": [...], "std": [...]}, saved as JSON.
"""
import json

import numpy as np

from app.features import FEATURES


def fit(X):
    """Compute mean and std per column (columns in FEATURES order)."""
    X = np.asarray(X, dtype=np.float64)
    if X.ndim != 2 or X.shape[1] != len(FEATURES):
        raise ValueError(f"expected shape (n, {len(FEATURES)}), got {X.shape}")
    mean = X.mean(axis=0)
    std = X.std(axis=0)
    std[std == 0] = 1.0  # constant column: avoid division by zero
    return {"features": list(FEATURES), "mean": mean.tolist(), "std": std.tolist()}


def transform(X, params):
    """Scale X with saved params: (x - mean) / std, returned as float32."""
    if params["features"] != FEATURES:
        raise ValueError("preprocessing features do not match FEATURES")
    X = np.asarray(X, dtype=np.float64)
    mean = np.asarray(params["mean"])
    std = np.asarray(params["std"])
    return ((X - mean) / std).astype(np.float32)


def save(params, path):
    with open(path, "w", encoding="utf-8") as f:
        json.dump(params, f, indent=2)


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)
