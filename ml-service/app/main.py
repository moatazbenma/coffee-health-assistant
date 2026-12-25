"""FastAPI ML service: GET /health and POST /predict (see docs/API_CONTRACT.md section 9).

The model and preprocessing are loaded once, when the service starts.
Request bodies are never logged.
"""
import os
from contextlib import asynccontextmanager
from typing import Annotated

import numpy as np
from fastapi import FastAPI
from pydantic import BaseModel, ConfigDict, Field

from app import preprocessing
from app.features import FEATURES, RANGES

ART_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "artifacts")

def IntIn(name):
    """A required strict int whose range comes from app/features.py."""
    low, high = RANGES[name]
    return Annotated[int, Field(strict=True, ge=low, le=high)]


class PredictItem(BaseModel):
    """One user x product row. Same names and order as FEATURES; extra fields are rejected."""
    model_config = ConfigDict(extra="forbid")
    user_age: IntIn("user_age")
    user_caffeine_sensitivity: IntIn("user_caffeine_sensitivity")
    user_sweetness: IntIn("user_sweetness")
    user_bitterness: IntIn("user_bitterness")
    user_acidity: IntIn("user_acidity")
    user_milkiness: IntIn("user_milkiness")
    product_sweetness: IntIn("product_sweetness")
    product_bitterness: IntIn("product_bitterness")
    product_acidity: IntIn("product_acidity")
    product_milkiness: IntIn("product_milkiness")
    product_caffeine_mg: IntIn("product_caffeine_mg")
    product_sugar_g: IntIn("product_sugar_g")
    product_contains_lactose: IntIn("product_contains_lactose")
    past_orders_this_product: IntIn("past_orders_this_product")
    past_orders_same_category: IntIn("past_orders_same_category")


assert list(PredictItem.model_fields) == FEATURES, "PredictItem fields must equal FEATURES"


class PredictRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    items: list[PredictItem] = Field(min_length=1, max_length=100)


class PredictResponse(BaseModel):
    scores: list[float]
    model: str


state = {}


@asynccontextmanager
async def lifespan(app):
    import tensorflow as tf  # imported here so start-up loads it once

    state["model"] = tf.keras.models.load_model(os.path.join(ART_DIR, "model.keras"))
    state["params"] = preprocessing.load(os.path.join(ART_DIR, "preprocessing.json"))
    yield
    state.clear()


app = FastAPI(title="Coffee ML service", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "model": "mlp"}


@app.post("/predict", response_model=PredictResponse)
def predict(request: PredictRequest):
    X = np.array([[getattr(item, name) for name in FEATURES] for item in request.items])
    Xs = preprocessing.transform(X, state["params"])
    probs = state["model"](Xs, training=False).numpy().ravel()
    scores = [float(min(1.0, max(0.0, p))) for p in probs]
    return {"scores": scores, "model": "mlp"}
