"""API tests for /health and /predict. They use the committed artifacts (run train.py first)."""
import pytest
from fastapi.testclient import TestClient

from app.main import app

VALID_ITEM = {
    "user_age": 25,
    "user_caffeine_sensitivity": 1,
    "user_sweetness": 4,
    "user_bitterness": 2,
    "user_acidity": 3,
    "user_milkiness": 5,
    "product_sweetness": 3,
    "product_bitterness": 2,
    "product_acidity": 2,
    "product_milkiness": 5,
    "product_caffeine_mg": 120,
    "product_sugar_g": 8,
    "product_contains_lactose": 1,
    "past_orders_this_product": 2,
    "past_orders_same_category": 3,
}


@pytest.fixture(scope="module")
def client():
    with TestClient(app) as c:  # "with" runs the start-up that loads the model
        yield c


def test_health(client):
    r = client.get("/health")
    assert r.status_code == 200
    assert r.json() == {"status": "ok", "model": "mlp"}


def test_predict_valid_returns_one_score_in_range(client):
    r = client.post("/predict", json={"items": [VALID_ITEM]})
    assert r.status_code == 200
    body = r.json()
    assert body["model"] == "mlp"
    assert len(body["scores"]) == 1
    assert 0.0 <= body["scores"][0] <= 1.0


def test_predict_many_items_keeps_order_and_length(client):
    good = dict(VALID_ITEM)  # perfect flavor match + past orders
    good.update(product_sweetness=4, product_bitterness=2, product_acidity=3, product_milkiness=5,
                past_orders_this_product=5, past_orders_same_category=8)
    bad = dict(VALID_ITEM)  # far from the user's taste, never ordered
    bad.update(product_sweetness=1, product_bitterness=5, product_acidity=1, product_milkiness=1,
               past_orders_this_product=0, past_orders_same_category=0)
    items = [good, bad, VALID_ITEM]
    r = client.post("/predict", json={"items": items})
    assert r.status_code == 200
    scores = r.json()["scores"]
    assert len(scores) == 3
    assert all(0.0 <= s <= 1.0 for s in scores)
    # Same items alone give the same score -> the order is kept
    for item, score in zip(items, scores):
        single = client.post("/predict", json={"items": [item]}).json()["scores"][0]
        assert single == pytest.approx(score, abs=1e-5)
    assert scores[0] > scores[1]


def test_missing_field_is_422(client):
    item = dict(VALID_ITEM)
    del item["user_age"]
    assert client.post("/predict", json={"items": [item]}).status_code == 422


@pytest.mark.parametrize("field,value", [
    ("user_sweetness", 9),
    ("user_sweetness", 0),
    ("user_caffeine_sensitivity", 3),
    ("product_contains_lactose", 2),
    ("product_caffeine_mg", -1),
    ("user_age", 121),
])
def test_out_of_range_is_422(client, field, value):
    item = dict(VALID_ITEM, **{field: value})
    assert client.post("/predict", json={"items": [item]}).status_code == 422


@pytest.mark.parametrize("value", ["25", 25.5, None, True])
def test_non_int_value_is_422(client, value):
    item = dict(VALID_ITEM, user_age=value)
    assert client.post("/predict", json={"items": [item]}).status_code == 422


def test_extra_field_is_422(client):
    item = dict(VALID_ITEM, user_id=7)
    assert client.post("/predict", json={"items": [item]}).status_code == 422


def test_empty_items_is_422(client):
    assert client.post("/predict", json={"items": []}).status_code == 422


def test_more_than_100_items_is_422(client):
    assert client.post("/predict", json={"items": [VALID_ITEM] * 101}).status_code == 422


def test_100_items_is_ok(client):
    r = client.post("/predict", json={"items": [VALID_ITEM] * 100})
    assert r.status_code == 200
    assert len(r.json()["scores"]) == 100
