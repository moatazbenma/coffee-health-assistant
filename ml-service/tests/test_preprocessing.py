import os

import numpy as np

from app import preprocessing
from app.features import FEATURES

ART_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "artifacts")


def test_fit_transform_round_trip(tmp_path):
    rng = np.random.default_rng(0)
    X = rng.integers(0, 100, size=(50, len(FEATURES))).astype(float)
    X[:, 0] = 7  # constant column must not divide by zero
    params = preprocessing.fit(X)

    path = tmp_path / "pre.json"
    preprocessing.save(params, path)
    loaded = preprocessing.load(path)
    assert loaded == params

    Xs = preprocessing.transform(X, loaded)
    assert Xs.shape == X.shape
    assert np.all(np.isfinite(Xs))
    np.testing.assert_allclose(Xs[:, 1:].mean(axis=0), 0, atol=1e-5)
    np.testing.assert_allclose(Xs[:, 1:].std(axis=0), 1, atol=1e-4)
    # Undo the scaling -> original values
    back = Xs * np.array(loaded["std"]) + np.array(loaded["mean"])
    np.testing.assert_allclose(back, X, atol=1e-3)


def test_feature_order_matches_features():
    X = np.ones((3, len(FEATURES)))
    assert preprocessing.fit(X)["features"] == FEATURES


def test_saved_artifact_uses_features():
    params = preprocessing.load(os.path.join(ART_DIR, "preprocessing.json"))
    assert params["features"] == FEATURES
    assert len(params["mean"]) == len(params["std"]) == len(FEATURES)
