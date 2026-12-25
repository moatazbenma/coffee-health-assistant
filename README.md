# Coffee Ordering System with Personalized Health & Flavor Assistant

A small university team project. Customers order coffee, pay with a **simulated** QRIS payment, watch their daily
caffeine and get drink recommendations from a small neural network that are then filtered by health rules.
Admins manage products and orders and see sales analytics.

It runs only on your own computer. There is no hosting, no real payment and no real money.

## Screenshots (taken from the running app)

| Recommendations | Simulated QRIS payment |
|---|---|
| ![Recommendations](docs/screenshots/recommendations.png) | ![Payment](docs/screenshots/payment.png) |

| My caffeine | Admin analytics |
|---|---|
| ![Caffeine](docs/screenshots/caffeine.png) | ![Analytics](docs/screenshots/admin-analytics.png) |

More: [menu](docs/screenshots/menu.png), [phone width 360 px](docs/screenshots/phone-menu.png).

## Features

- **Auth**: register, login, logout. Roles `CUSTOMER` and `ADMIN`. Server-side session (HttpOnly cookie), CSRF
  protection, BCrypt passwords. Registration always creates a `CUSTOMER`. Roles are checked in the backend.
- **Profile**: name, age, caffeine sensitivity, pregnant, lactose intolerant, limits sugar, optional personal daily
  caffeine limit, and flavor preferences (sweetness, bitterness, acidity, milkiness, 1-5). Only the customer can see
  it; admins cannot. Health data is never logged.
- **Products**: 12 seeded drinks (including decaf and lactose-free ones). Customers browse and filter by category;
  admins add, edit, make unavailable, and delete only products that were never ordered or recommended.
- **Cart and orders**: the cart lives in the browser. Checkout sends only product ids and quantities; the backend
  checks availability and computes the total from database prices. Each order item stores its unit price and caffeine.
- **Simulated QRIS payment**: `PaymentProvider` interface with one `MockQrisProvider`. Checkout creates a `PENDING`
  payment with a fake QR code. "Simulate payment" makes the mock provider send an HMAC-SHA256 signed webhook to the
  backend; the page polls the status. Signature, reference and amount are verified; duplicate events (same event id)
  change nothing; payments expire after 15 minutes; a failed payment can be simulated too. Order status and payment
  status are separate, and an unpaid order cannot move to `PREPARING`.
- **Recommendations**: the backend sends 15 numeric features per available product to the ML service
  (no names, emails or ids), gets a score 0-1 per product, then removes products that break the health rules
  (lactose, remaining daily caffeine, high sugar), and returns the top 3 with a reason built from real values.
  History is saved. If the ML service is down or slower than 2 s, the API returns 503 and the rest of the app works.
- **Caffeine monitoring**: today and the last 7 days, from paid orders only, by payment time in Asia/Jakarta.
  Limits: 400 mg adults, 200 mg if pregnant or high sensitivity, 100 mg under 18, or your lower personal limit.
  Warnings at 80% and 100%. "General information only, not medical advice."
- **Admin analytics**: total paid sales, sales per day (7 days), top 5 products, payments per status, how often each
  product was recommended. Totals only, never a customer's health data.

## Architecture

```mermaid
flowchart LR
  B[Browser<br/>React + Vite] -->|/api over same origin<br/>session cookie + CSRF| F[frontend container<br/>nginx :5173]
  F -->|proxy /api| S[Spring Boot backend<br/>:8080 in Docker, 127.0.0.1:8081 on host]
  S -->|JPA + Flyway| M[(MySQL 8<br/>127.0.0.1:3307)]
  S -->|POST /predict<br/>15 numeric features, 2 s timeout| ML[FastAPI + Keras MLP<br/>:8000]
  S -->|MockQrisProvider:<br/>signed webhook| S
```

- React talks only to Spring Boot. Only Spring Boot talks to MySQL and the ML service.
- Backend: one Spring Boot app, one package per module (`auth`, `profile`, `product`, `order`, `payment`,
  `recommendation`, `caffeine`, `analytics`, plus `common`), each controller -> service -> repository, DTOs in the API.
- The exact API is in [docs/API_CONTRACT.md](docs/API_CONTRACT.md). Design choices are in
  [docs/DECISIONS.md](docs/DECISIONS.md).

| Part | Technology | Folder | Port on your computer |
|---|---|---|---|
| Frontend | React 19 + Vite, plain JavaScript, React Router | `frontend/` | 127.0.0.1:5173 |
| Backend | Java 21, Spring Boot 3.5, Maven, JPA, Security, Flyway | `backend/` | 127.0.0.1:8081 (8080 inside Docker) |
| ML service | Python 3.12, FastAPI, TensorFlow/Keras | `ml-service/` | 127.0.0.1:8000 |
| Database | MySQL 8 | Docker | 127.0.0.1:3307 |

The backend uses host port **8081** because 8080 was already taken on the development computer
(see DECISIONS #2). Change `BACKEND_HOST_PORT` in `.env` if you like.

## Test accounts

Created automatically on the first start (only if the database has no users), together with a few past paid orders
so the charts are not empty. The emails and passwords are in **`.env`** (copied from `.env.example`):
`SEED_ADMIN_EMAIL` / `SEED_ADMIN_PASSWORD` and `SEED_CUSTOMER_EMAIL` / `SEED_CUSTOMER_PASSWORD`.
The values in `.env.example` are local demo values only; change them in your own `.env`.

## How to run (Docker)

Needs Docker Desktop and about 15 GB of free disk space (the TensorFlow image is large).

```bash
cp .env.example .env          # Windows PowerShell: Copy-Item .env.example .env
docker compose up --build
```

Then open http://localhost:5173. The ML model is already trained and committed, so nothing needs training.
Stop with `Ctrl+C`; `docker compose down -v` also deletes the database volume.

## How to run without Docker (development)

Needs Java 21, Node 22, Python 3.12 and a MySQL 8 server on port 3307 with database `coffee` and user
`coffee` / `coffee_local_pw` (the values from `.env.example`).

```bash
# 1. ML service
cd ml-service
py -3.12 -m venv .venv            # Linux/macOS: python3.12 -m venv .venv
.venv/Scripts/pip install -r requirements.txt   # Linux/macOS: .venv/bin/pip
.venv/Scripts/python -m uvicorn app.main:app --host 127.0.0.1 --port 8000

# 2. Backend (new terminal, from the project root; Git Bash)
set -a; . ./.env; set +a
export DB_URL=jdbc:mysql://localhost:3307/coffee DB_USER=coffee DB_PASSWORD=coffee_local_pw
cd backend && ./mvnw spring-boot:run       # listens on 8081

# 3. Frontend (new terminal)
cd frontend && npm install && npm run dev  # http://localhost:5173, proxies /api to 8081
```

## How to test

```bash
cd backend && ./mvnw test                          # 74 tests, uses H2 in MySQL mode (no Docker needed)
cd ml-service && .venv/Scripts/python -m pytest -q  # 21 tests
cd frontend && npm run build                       # production build
```

The backend tests cover the required cases: customers cannot open admin endpoints or other customers' orders; the
total uses database prices even if the browser sends a price; webhooks with a wrong signature or amount are rejected;
a duplicate webhook changes neither the payment nor caffeine totals; unpaid orders add no caffeine and the day changes
at midnight Jakarta time; each health rule removes the right products; with the ML service stopped, recommendations
return 503 and ordering still works. The ML tests check that `/predict` returns valid scores and rejects invalid input.

## How to retrain the model

```bash
cd ml-service
.venv/Scripts/python generate_data.py   # 5,000 synthetic rows, fixed seed 42 -> data/synthetic.csv
.venv/Scripts/python train.py           # -> artifacts/model.keras, preprocessing.json, metrics.json
```

`train.py` splits 70/15/15 (train/validation/test), fits the scaler on the training data only, trains an MLP
(Dense 32 -> 16 -> 1) with early stopping, and compares it with a logistic regression baseline. The API uses the same
preprocessing code (`app/preprocessing.py`) and loads the model once at start-up. Restart the ML service (or rebuild
its image) after retraining. Details: [ml-service/README_ML.md](ml-service/README_ML.md).

### Model metrics (test set, 750 rows)

| Model | Accuracy | Precision | Recall | F1 | ROC AUC |
|---|---|---|---|---|---|
| MLP (32-16) | 0.784 | 0.761 | 0.774 | 0.767 | 0.868 |
| Logistic regression | 0.644 | 0.636 | 0.528 | 0.577 | 0.699 |

**The data is synthetic.** The label was generated from a formula (flavor match, past orders, random noise), so
these numbers only show that the model learns that formula. They do **not** prove real-world quality.

## Known limits

- Payments are simulated. There is no real QRIS provider and no real money.
- The model is trained on synthetic data only (see above).
- The caffeine limits are fixed defaults from configuration. General information only, not medical advice.
- Payment expiry is checked when a payment is read or used (no background job); analytics expires due payments
  before counting.
- Backend tests run on H2 in MySQL mode, not on MySQL itself. The app itself was run against MySQL 8.0
  (Flyway migrations and Hibernate schema validation passed). `docker-compose.yml` uses `mysql:8.4` (current 8.x LTS), which was not run.
- **Not verified with Docker:** during development the computer's disk filled up and Docker Desktop's engine then
  crashed on start, so `docker compose up --build` could not be run. The end-to-end path was tested with the same
  services started locally (MySQL 8.0, backend jar, FastAPI, Vite). See [docs/PROGRESS.md](docs/PROGRESS.md).
- A malformed URL such as `/api/payments//simulate` is rejected by Spring Security's firewall with Spring's default
  error body instead of the project's error format.
- No password reset, email, delivery tracking or real payment, on purpose (out of scope).

## Project structure

```
backend/      Spring Boot app (com.coffee.<module>), Flyway migrations, tests
frontend/     React app (src/pages, src/components, src/api.js), nginx config for Docker
ml-service/   generate_data.py, train.py, app/ (FastAPI), artifacts/ (trained model), tests/
docs/         API_CONTRACT.md, DECISIONS.md, PROGRESS.md, screenshots/
.claude/      subagent definitions used to build the project
AGENT_PROMPT.md  the original project brief
```

## How it was built

The project was built by a "master" Claude Code session with four subagents (backend-dev, frontend-dev, ml-dev,
reviewer) working from a shared API contract, phase by phase, with a review after each phase.
See [docs/PROGRESS.md](docs/PROGRESS.md).
