# Task: build "Coffee Ordering System with Personalized Health & Flavor Assistant"

(This is the original project brief. Subagents read the sections named in their task.)

## Scope

Keep it small: simple code, few libraries, clean basic UI. A teammate should be able to read and explain every file.

**Do not build:** cloud hosting, deployment, CI/CD, Kubernetes, Kafka, Redis, microservices, a mobile app, email sending, password reset, delivery tracking, real payments, a chatbot, or any feature not listed here.

## Architecture (fixed, do not change)

| Part | Technology | Folder / port |
|---|---|---|
| Frontend | React + Vite, plain JavaScript, React Router | `frontend/` : 5173 |
| Backend | Java 21, Spring Boot 3, Maven, Spring Data JPA, Spring Security, Flyway | `backend/` : 8080 |
| ML service | Python, FastAPI, TensorFlow/Keras MLP | `ml-service/` : 8000 |
| Database | MySQL 8 | Docker : 3307 on my computer |

- One `docker-compose.yml` starts all four parts with `docker compose up --build`. Bind all ports to `127.0.0.1`.
- React calls only Spring Boot. Only Spring Boot calls MySQL and the ML service.
- The backend is ONE application with a package per module: `auth`, `profile`, `product`, `order`, `payment`, `recommendation`, `caffeine`, `analytics`. Each uses controller -> service -> repository, with DTOs in the API (never return JPA entities).
- Settings and secrets come from `.env`. Commit only `.env.example`, with safe local values.

## Features

### 1. Auth
Register, login, logout. Roles: `CUSTOMER`, `ADMIN`. Use a server-side session with an HttpOnly cookie, CSRF protection and BCrypt passwords. Registration always creates a `CUSTOMER`. The backend checks roles; hiding a button in React is not enough.

### 2. Profile
- Personal: name, age.
- Health: caffeine sensitivity (LOW/MEDIUM/HIGH), pregnant (yes/no), lactose intolerant (yes/no), limits sugar (yes/no), optional personal daily caffeine limit in mg.
- Flavor, each from 1 to 5: sweetness, bitterness, acidity, milkiness.
- A customer can read and change only their own profile. Admins cannot see health data. Never write health data to logs.

### 3. Products
Name, description, category, price in IDR (whole number), caffeine mg, sugar g, contains lactose, the four flavor values, available yes/no. Customers browse and filter by category. Admins add, edit and turn availability on/off. Do not delete products that have orders. Seed 12 products, including decaf and lactose-free ones.

### 4. Cart and orders
The cart stays in React. At checkout the browser sends only product ids and quantities. The backend checks availability and calculates the total from database prices. Save the unit price and caffeine mg in each order item, so old orders do not change when a product is edited. Customers see their own order history. Admins see all orders and update order status.

### 5. QRIS payment (simulated)
- Create a `PaymentProvider` interface with one implementation, `MockQrisProvider`. No real provider and no real money. The UI must clearly say "Simulated QRIS - no real payment".
- Flow: checkout creates the order and a `PENDING` payment -> page shows a QR code image with a fake payload -> a "Simulate payment" button asks the mock provider to pay -> the mock provider sends a webhook to the backend -> the page polls the payment status.
- The webhook is signed with HMAC-SHA256 using a secret from `.env`. Verify signature, payment reference and amount before any update. The React app never marks a payment as paid.
- The same webhook received twice must change nothing the second time (unique event id in the database).
- Payments expire after 15 minutes. Also allow simulating a failed payment.
- Keep two separate fields: order status (`CREATED`, `PREPARING`, `COMPLETED`, `CANCELLED`) and payment status (`PENDING`, `PAID`, `FAILED`, `EXPIRED`). An unpaid order cannot move to `PREPARING`.

### 6. Recommendation
1. The backend collects profile, flavor preferences, recent orders and today's caffeine.
2. It sends numeric features for each available product to `POST /predict`. Do not send names, emails or user ids.
3. The ML service returns a score from 0 to 1 per product.
4. The backend applies the health rules AFTER the model: remove products containing lactose for lactose-intolerant users; remove products that would exceed the user's remaining daily caffeine; remove high-sugar products for users limiting sugar.
5. Return the top 3 with a short reason built from the real matching values and rules. Save them in recommendation history.

If the ML service is down or slow (2 second timeout), return HTTP 503 with a clear message. The rest of the app must still work. Do not invent replacement recommendations. If no product passes the rules, say so.

### 7. Caffeine monitoring
Caffeine for today and the last 7 days, counting only orders whose payment is `PAID`, dated by payment time in the `Asia/Jakarta` time zone. Calculate it from the saved order items; do not store a second copy.
Default daily limits, kept in configuration: 400 mg for adults, 200 mg if pregnant or HIGH sensitivity. For users under 18, use 100 mg. If the user sets a personal limit, use the lower value. Show a warning at 80% and at 100%.
Show this text beside caffeine and recommendations: "General information only, not medical advice."

### 8. Admin analytics
One page: total paid sales, sales per day (last 7 days), top 5 products, payment count per status, and how many times each product was recommended. Show totals only, never a customer's health data.

## ML model

- `generate_data.py` creates about 5,000 synthetic rows with a fixed random seed: user features + product features -> liked (0/1). Base the label on flavor match and past orders, plus random noise.
- `train.py` splits train/validation/test, fits preprocessing on training data only, trains a small MLP (two hidden layers, for example 32 and 16), and saves the model, the preprocessing and `metrics.json` in `ml-service/artifacts/`.
- Compare the MLP with a logistic regression baseline and report the real numbers for both, even if the MLP is not better.
- Use the same preprocessing code for training and prediction. Load the model once, when the service starts.
- Commit the small trained model so the app starts without training. The README explains how to retrain.
- State clearly in the README that the data is synthetic, so the metrics do not prove real-world quality.

## Frontend pages

Customer: Login/Register, Menu, Cart and Checkout, Payment, My Orders, Recommendations, My Caffeine, Profile.
Admin: Products, Orders, Analytics.
Every page handles loading, empty and error states and works on a phone screen.

## Seed data

Seed one admin and one customer for local use, plus a few past paid orders so the charts are not empty. Take their passwords from `.env`.

## Required tests

Keep tests few but useful:
- A customer cannot open admin endpoints or another customer's order.
- The total uses database prices, even if the browser sends another price.
- A webhook with a wrong signature or wrong amount is rejected.
- A duplicate webhook does not change payment or caffeine totals.
- Unpaid orders add no caffeine; the day changes at midnight Jakarta time.
- Each health rule removes the correct products.
- With the ML service stopped, recommendations return 503 and ordering still works.
- `/predict` returns valid scores and rejects invalid input.

## Rules for every agent

- Only change files in the folder you own. Never run git commit or git push (only the master uses Git).
- If a test or build fails, find the cause and fix it. Never delete, skip or weaken a test to make it pass.
- Do not install programs on the system or change its settings. Project-local tooling (Maven wrapper, `npm install`, a `.venv`) is fine.
- Do not fake results. Report only what you actually ran.
- If you need a change in `docs/API_CONTRACT.md`, do not edit it: report it to the master.
