"""Train the MLP and a logistic regression baseline on data/synthetic.csv.

Saves to artifacts/: model.keras, preprocessing.json, metrics.json.
The data is synthetic, so these metrics do not prove real-world quality.
"""
import json
import os

import numpy as np
import tensorflow as tf
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score, precision_score, recall_score, roc_auc_score
from sklearn.model_selection import train_test_split

from app import preprocessing
from app.features import FEATURES

SEED = 42
HERE = os.path.dirname(os.path.abspath(__file__))
DATA_PATH = os.path.join(HERE, "data", "synthetic.csv")
ART_DIR = os.path.join(HERE, "artifacts")


def load_data():
    with open(DATA_PATH, encoding="utf-8") as f:
        header = f.readline().strip().split(",")
    if header != FEATURES + ["liked"]:
        raise ValueError("CSV columns do not match FEATURES + liked")
    data = np.loadtxt(DATA_PATH, delimiter=",", skiprows=1)
    return data[:, :-1], data[:, -1].astype(int)


def evaluate(y_true, prob):
    pred = (prob >= 0.5).astype(int)
    return {
        "accuracy": round(float(accuracy_score(y_true, pred)), 4),
        "precision": round(float(precision_score(y_true, pred, zero_division=0)), 4),
        "recall": round(float(recall_score(y_true, pred, zero_division=0)), 4),
        "f1": round(float(f1_score(y_true, pred, zero_division=0)), 4),
        "roc_auc": round(float(roc_auc_score(y_true, prob)), 4),
    }


def build_mlp(n_features):
    model = tf.keras.Sequential([
        tf.keras.Input(shape=(n_features,)),
        tf.keras.layers.Dense(32, activation="relu"),
        tf.keras.layers.Dense(16, activation="relu"),
        tf.keras.layers.Dense(1, activation="sigmoid"),
    ])
    model.compile(optimizer=tf.keras.optimizers.Adam(learning_rate=0.001),
                  loss="binary_crossentropy", metrics=["accuracy"])
    return model


def main():
    tf.keras.utils.set_random_seed(SEED)
    X, y = load_data()

    # 70% train, 15% validation, 15% test (stratified by label)
    X_train, X_tmp, y_train, y_tmp = train_test_split(X, y, test_size=0.30, stratify=y, random_state=SEED)
    X_val, X_test, y_val, y_test = train_test_split(X_tmp, y_tmp, test_size=0.50, stratify=y_tmp, random_state=SEED)

    # Fit the scaler on TRAIN only, then apply it to every split
    params = preprocessing.fit(X_train)
    Xs_train, Xs_val, Xs_test = (preprocessing.transform(a, params) for a in (X_train, X_val, X_test))

    model = build_mlp(len(FEATURES))
    early_stop = tf.keras.callbacks.EarlyStopping(monitor="val_loss", patience=10, restore_best_weights=True)
    history = model.fit(Xs_train, y_train, validation_data=(Xs_val, y_val), epochs=200,
                        batch_size=32, callbacks=[early_stop], verbose=0)
    mlp_prob = model.predict(Xs_test, verbose=0).ravel()

    baseline = LogisticRegression(max_iter=1000, random_state=SEED).fit(Xs_train, y_train)
    lr_prob = baseline.predict_proba(Xs_test)[:, 1]

    metrics = {
        "data": "synthetic",
        "seed": SEED,
        "rows": int(len(y)),
        "split": {"train": int(len(y_train)), "validation": int(len(y_val)), "test": int(len(y_test))},
        "positive_rate": round(float(y.mean()), 4),
        "mlp_epochs_trained": len(history.history["loss"]),
        "test_metrics": {
            "mlp": evaluate(y_test, mlp_prob),
            "logistic_regression": evaluate(y_test, lr_prob),
        },
    }

    os.makedirs(ART_DIR, exist_ok=True)
    model.save(os.path.join(ART_DIR, "model.keras"))
    preprocessing.save(params, os.path.join(ART_DIR, "preprocessing.json"))
    with open(os.path.join(ART_DIR, "metrics.json"), "w", encoding="utf-8") as f:
        json.dump(metrics, f, indent=2)

    print(f"Test set: {len(y_test)} rows (synthetic data)")
    print(f"{'model':<22}" + "".join(f"{k:>11}" for k in metrics["test_metrics"]["mlp"]))
    for name, m in metrics["test_metrics"].items():
        print(f"{name:<22}" + "".join(f"{v:>11.4f}" for v in m.values()))


if __name__ == "__main__":
    main()
