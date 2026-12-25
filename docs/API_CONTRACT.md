# API Contract

Owner: master agent. Subagents must not edit this file; report needed changes to the master.

Base URL (browser): `/api` on the same origin as the React app.
- Local dev: Vite dev server (5173) proxies `/api` to the backend (`http://localhost:8081`).
- Docker: nginx in the frontend container (5173) proxies `/api` to `backend:8080`.
So the browser never needs CORS. The backend does not enable CORS.

All bodies are JSON (`Content-Type: application/json`). Dates/times are ISO-8601 strings.
`Instant` values are UTC with `Z` (e.g. `2026-12-25T03:00:00Z`). Plain dates (`2026-12-25`) are Asia/Jakarta calendar dates.
Money is IDR as a whole number (`integer`). Caffeine in mg (`integer`), sugar in g (`integer`).

---

## 1. Conventions

### 1.1 Auth, session, CSRF

- Server-side session (Spring Security). Session cookie `JSESSIONID`, `HttpOnly`, `SameSite=Lax`.
- CSRF: Spring `CookieCsrfTokenRepository.withHttpOnlyFalse()`. The backend sets cookie `XSRF-TOKEN`.
  The browser sends its value in header `X-XSRF-TOKEN` on every `POST`, `PUT`, `PATCH`, `DELETE`.
- The frontend calls `GET /api/auth/csrf` once on start-up (and again after login/logout/register,
  because the token changes) so the cookie exists. Use the request handler
  `CsrfTokenRequestAttributeHandler` (plain, not XOR) so the cookie value can be sent back as-is.
- CSRF is NOT required only for `POST /api/payments/webhook` (server-to-server, protected by HMAC).
- Unauthenticated request to a protected endpoint: `401` (no redirect, no HTML login page).
- Authenticated but wrong role: `403`.

### 1.2 Error format (every 4xx/5xx)

```json
{
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Human readable message",
  "timestamp": "2026-12-25T03:00:00Z",
  "fieldErrors": { "age": "must be between 1 and 120" }
}
```
`fieldErrors` is present only for `VALIDATION_ERROR` (may be `{}` otherwise or omitted).

Error codes used:

| HTTP | code | When |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Bean validation failed / malformed JSON |
| 400 | `PROFILE_INCOMPLETE` | Recommendations requested but profile has no age |
| 400 | `AMOUNT_MISMATCH` | Webhook amount differs from payment amount |
| 401 | `UNAUTHORIZED` | Not logged in |
| 401 | `BAD_CREDENTIALS` | Login failed |
| 401 | `INVALID_SIGNATURE` | Webhook signature missing or wrong |
| 403 | `FORBIDDEN` | Wrong role, or CSRF token missing/invalid |
| 404 | `NOT_FOUND` | Unknown id, or resource owned by another customer |
| 404 | `UNKNOWN_REFERENCE` | Webhook payment reference not found |
| 409 | `EMAIL_TAKEN` | Register with existing email |
| 409 | `PRODUCT_UNAVAILABLE` | Checkout contains an unavailable or unknown product |
| 409 | `PRODUCT_HAS_ORDERS` | Delete product that appears in an order or in recommendation history |
| 409 | `INVALID_STATUS_CHANGE` | Order status change not allowed (e.g. unpaid -> PREPARING) |
| 409 | `PAYMENT_NOT_PENDING` | Simulate/webhook on a payment that is not `PENDING` (paid, failed or expired) |
| 405 | `METHOD_NOT_ALLOWED` | HTTP method not supported |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Body is not JSON |
| 503 | `ML_UNAVAILABLE` | ML service down, slow (> 2 s) or returned bad data |
| 500 | `INTERNAL_ERROR` | Anything else (message must not leak internals) |

### 1.3 Enums

- `Role`: `CUSTOMER`, `ADMIN`
- `CaffeineSensitivity`: `LOW`, `MEDIUM`, `HIGH`
- `Category`: `ESPRESSO`, `MILK_COFFEE`, `COLD_COFFEE`, `TEA`, `NON_COFFEE`
- `OrderStatus`: `CREATED`, `PREPARING`, `COMPLETED`, `CANCELLED`
- `PaymentStatus`: `PENDING`, `PAID`, `FAILED`, `EXPIRED`
- `WarningLevel`: `NONE`, `WARNING_80`, `LIMIT_100`
- `LimitSource`: `ADULT_DEFAULT`, `PREGNANT_OR_HIGH_SENSITIVITY`, `UNDER_18`, `PERSONAL`

### 1.4 Access summary

| Path | Who |
|---|---|
| `GET /api/auth/csrf`, `POST /api/auth/register`, `POST /api/auth/login` | anyone |
| `GET /api/products`, `GET /api/products/{id}`, `GET /api/products/categories` | anyone |
| `POST /api/payments/webhook` | anyone (HMAC protected, no CSRF) |
| `GET /api/auth/me`, `POST /api/auth/logout` | any logged-in user |
| `/api/profile`, `/api/orders/**`, `/api/payments/{id}`, `/api/payments/{id}/simulate`, `/api/recommendations/**`, `/api/caffeine` | `CUSTOMER` only |
| `/api/admin/**` | `ADMIN` only |

---

## 2. Auth (`auth` package)

### GET /api/auth/csrf
Response `200`: `{ "headerName": "X-XSRF-TOKEN", "token": "..." }` (also sets `XSRF-TOKEN` cookie).

### POST /api/auth/register
Request:
```json
{ "email": "ana@example.com", "password": "secret123", "name": "Ana" }
```
Validation: email valid, max 120; password 8..72 chars; name 1..80.
Always creates role `CUSTOMER` (a `role` field in the body is ignored). Also creates the user's profile
with defaults (age `null`, sensitivity `MEDIUM`, all booleans `false`, personal limit `null`, all flavors `3`).
Logs the user in (session created).
Response `201`: `UserDto`
```json
{ "id": 5, "email": "ana@example.com", "name": "Ana", "role": "CUSTOMER" }
```
Errors: `400 VALIDATION_ERROR`, `409 EMAIL_TAKEN`.

### POST /api/auth/login
Request: `{ "email": "...", "password": "..." }`
Response `200`: `UserDto`. Errors: `401 BAD_CREDENTIALS`.
The session id is changed on login (session fixation protection).

### POST /api/auth/logout
Response `204`. Invalidates the session.

### GET /api/auth/me
Response `200`: `UserDto`. `401 UNAUTHORIZED` when not logged in.

---

## 3. Profile (`profile` package) — CUSTOMER only, own profile only

There is no profile id in the URL: the profile is always the logged-in user's.

`ProfileDto`:
```json
{
  "name": "Ana",
  "age": 25,
  "caffeineSensitivity": "MEDIUM",
  "pregnant": false,
  "lactoseIntolerant": true,
  "limitsSugar": false,
  "dailyCaffeineLimitMg": null,
  "sweetness": 4,
  "bitterness": 2,
  "acidity": 3,
  "milkiness": 5,
  "complete": true
}
```
`complete` = `age != null` (read only).

### GET /api/profile
Response `200`: `ProfileDto`.

### PUT /api/profile
Request: same as `ProfileDto` without `complete`.
Validation: name 1..80 (required); age 1..120 (required on PUT); caffeineSensitivity required;
booleans required; dailyCaffeineLimitMg null or 0..1000; flavors 1..5 required.
Response `200`: updated `ProfileDto`. Errors: `400 VALIDATION_ERROR`.
The backend never logs profile values.

---

## 4. Products (`product` package)

`ProductDto`:
```json
{
  "id": 1,
  "name": "Caffe Latte",
  "description": "Espresso with steamed milk",
  "category": "MILK_COFFEE",
  "priceIdr": 32000,
  "caffeineMg": 120,
  "sugarG": 8,
  "containsLactose": true,
  "sweetness": 3,
  "bitterness": 2,
  "acidity": 2,
  "milkiness": 5,
  "available": true
}
```

### GET /api/products?category=MILK_COFFEE
Public. Returns only `available = true` products, sorted by name. `category` optional.
Response `200`: `ProductDto[]`. Unknown category -> `400 VALIDATION_ERROR`.

### GET /api/products/categories
Response `200`: `["ESPRESSO","MILK_COFFEE","COLD_COFFEE","TEA","NON_COFFEE"]`

### GET /api/products/{id}
Response `200`: `ProductDto` (only if available, else `404`).

### GET /api/admin/products
ADMIN. All products including unavailable. Response `200`: `ProductDto[]`.

### POST /api/admin/products
ADMIN. Request: `ProductDto` without `id`. Validation: name 1..80, description 0..300, category required,
priceIdr 1..10000000, caffeineMg 0..1000, sugarG 0..200, flavors 1..5, booleans required.
Response `201`: `ProductDto`.

### PUT /api/admin/products/{id}
ADMIN. Same body as POST. Response `200`: `ProductDto`. Old orders keep their saved price/caffeine.

### PATCH /api/admin/products/{id}/availability
ADMIN. Request `{ "available": false }`. Response `200`: `ProductDto`.

### DELETE /api/admin/products/{id}
ADMIN. `204` if the product has no order items and no recommendation history rows, else `409 PRODUCT_HAS_ORDERS`.

### Seed products (12, Flyway migration)
Must include at least 2 decaf (`caffeineMg = 0` or very low, name contains "Decaf") and at least 4 lactose-free
(`containsLactose = false`), at least 2 high-sugar (> 20 g), spread over all 5 categories.

---

## 5. Orders (`order` package)

`OrderDto`:
```json
{
  "id": 12,
  "status": "CREATED",
  "createdAt": "2026-12-25T03:00:00Z",
  "totalIdr": 64000,
  "customerName": "Ana",
  "items": [
    { "productId": 1, "productName": "Caffe Latte", "quantity": 2,
      "unitPriceIdr": 32000, "caffeineMg": 120, "lineTotalIdr": 64000 }
  ],
  "payment": PaymentDto
}
```
`customerName` is the account name (no email, no health data). `items[].caffeineMg` is per unit, saved at order time.
`productName` is also saved at order time.

### POST /api/orders
CUSTOMER. Request — only ids and quantities:
```json
{ "items": [ { "productId": 1, "quantity": 2 } ] }
```
Validation: 1..20 items; quantity 1..20; productId required. Any other field (e.g. `price`) is ignored.
Duplicate productIds are merged (quantities summed); a merged quantity above 20 -> `400 VALIDATION_ERROR`.
The backend loads every product, rejects unknown/unavailable ones (`409 PRODUCT_UNAVAILABLE`),
computes the total from database prices, saves unit price, name and caffeine mg per item,
creates the order (`CREATED`) and a `PENDING` payment (expires 15 minutes after creation).
Response `201`: `OrderDto` (with `payment`).

### GET /api/orders
CUSTOMER. Own orders, newest first. Response `200`: `OrderDto[]`.

### GET /api/orders/{id}
CUSTOMER. Own order only. Another customer's order -> `404 NOT_FOUND`.

### GET /api/admin/orders
ADMIN. All orders, newest first. Response `200`: `OrderDto[]`.

### PATCH /api/admin/orders/{id}/status
ADMIN. Request `{ "status": "PREPARING" }`.
Allowed changes:
- `CREATED -> PREPARING` only if payment status is `PAID`
- `CREATED -> CANCELLED`
- `PREPARING -> COMPLETED`
- `PREPARING -> CANCELLED`
Anything else -> `409 INVALID_STATUS_CHANGE`. Response `200`: `OrderDto`.
Cancelling an order whose payment is still `PENDING` sets that payment to `FAILED` (so a cancelled order can never be paid).
Simulate and webhook on the payment of a `CANCELLED` order -> `409 PAYMENT_NOT_PENDING`.

---

## 6. Payments (`payment` package) — simulated QRIS

`PaymentDto`:
```json
{
  "id": 7,
  "orderId": 12,
  "reference": "QRIS-8F3A2C1D9B",
  "status": "PENDING",
  "amountIdr": 64000,
  "qrPayload": "SIMULATED-QRIS|ref=QRIS-8F3A2C1D9B|amount=64000|NO-REAL-PAYMENT",
  "createdAt": "2026-12-25T03:00:00Z",
  "expiresAt": "2026-12-25T03:15:00Z",
  "paidAt": null
}
```
The frontend renders `qrPayload` as a QR image (npm `qrcode`). The payload is fake and must contain `SIMULATED`.

Expiry: whenever a payment is read or used, if it is `PENDING` and now > `expiresAt`, the backend sets it to `EXPIRED`
first. An expired payment can never become `PAID`.

Design: interface `PaymentProvider` with methods
`String createQrPayload(String reference, long amountIdr)` and `void simulate(String reference, long amountIdr, String outcome)`.
One implementation `MockQrisProvider`. `simulate` builds a webhook event (random UUID `eventId`), signs the raw JSON body
with HMAC-SHA256 (secret `PAYMENT_WEBHOOK_SECRET`), and sends it with an HTTP POST to the backend's own webhook URL
(config `app.payment.webhook-url`, default `http://localhost:8080/api/payments/webhook`).

### GET /api/payments/{id}
CUSTOMER, own payment only (else `404`). Response `200`: `PaymentDto`. The Payment page polls this every 2 s.

### POST /api/payments/{id}/simulate
CUSTOMER, own payment only. Request `{ "outcome": "PAID" }` or `{ "outcome": "FAILED" }`.
Calls `MockQrisProvider.simulate(...)`. The browser never sets the status itself.
Response `202`: `PaymentDto` (status as read after the webhook call). `409 PAYMENT_NOT_PENDING` if not pending.

### POST /api/payments/webhook
Public, no CSRF, no session. Header `X-Signature: <lowercase hex HMAC-SHA256 of the exact raw request body>`.
Body:
```json
{ "eventId": "3f0e...uuid", "reference": "QRIS-8F3A2C1D9B", "amountIdr": 64000,
  "status": "PAID", "occurredAt": "2026-12-25T03:05:00Z" }
```
`status` is `PAID` or `FAILED`.
Processing order (nothing changes unless all checks pass):
1. Signature missing/wrong -> `401 INVALID_SIGNATURE` (constant-time compare).
2. Unknown reference -> `404 UNKNOWN_REFERENCE` (the payment row is then locked for the rest of the steps).
3. `eventId` already stored -> `200 {"result":"DUPLICATE"}` and nothing changes.
4. Amount differs -> `400 AMOUNT_MISMATCH`.
5. Payment not `PENDING` (after expiry check) -> `409 PAYMENT_NOT_PENDING`.
6. Store event id (table `payment_events`, unique column `event_id`), set status, set `paidAt` = server time now
   when `PAID`. Response `200 {"result":"APPLIED"}`.

---

## 7. Recommendations (`recommendation` package) — CUSTOMER

### POST /api/recommendations
No body. Steps:
1. Load the profile (`400 PROFILE_INCOMPLETE` if age is null), the user's paid orders from the last 30 days, today's caffeine.
2. For every available product build one feature row (see section 9) and call ML `POST /predict`
   with a total timeout of 2 s (connect 500 ms + read 1500 ms). Error, timeout or wrong number of scores -> `503 ML_UNAVAILABLE`
   with message `"Recommendation service is unavailable right now. Please try again later. Ordering still works."`
3. Apply health rules AFTER the model:
   - `lactoseIntolerant` -> remove `containsLactose = true`.
   - remaining = dailyLimit - todayMg (min 0); remove products with `caffeineMg > remaining`.
   - `limitsSugar` -> remove products with `sugarG > app.health.high-sugar-g` (default 20).
4. Sort by score desc, take top 3. Save to recommendation history (one row per recommended product).
5. If nothing passes: `200` with empty `recommendations` and a `message`.

Response `200`:
```json
{
  "generatedAt": "2026-12-25T03:00:00Z",
  "recommendations": [
    { "productId": 3, "productName": "Iced Oat Latte", "category": "COLD_COFFEE", "priceIdr": 35000,
      "caffeineMg": 120, "sugarG": 9, "containsLactose": false,
      "score": 0.87,   // raw model value, not rounded
      "reason": "Milkiness 5 matches your 5; lactose-free; 120 mg fits your remaining 280 mg today" }
  ],
  "removedByRules": { "lactose": 4, "caffeine": 1, "sugar": 2 },
  "message": null,
  "disclaimer": "General information only, not medical advice."
}
```
When empty: `"recommendations": []`, `"message": "No product passes your health rules right now."`.
`removedByRules` counts products removed by each rule (a product counts under the first rule that removed it, in the order lactose, caffeine, sugar).
`reason`: built from real values — the best flavor matches (`|product - preference| <= 1`), "lactose-free" if user is lactose intolerant,
caffeine vs remaining mg, "low sugar (X g)" if user limits sugar, "you ordered this before" if ordered in last 30 days.

### GET /api/recommendations/history
Last 10 recommendation runs, newest first:
```json
[ { "createdAt": "2026-12-25T03:00:00Z",
    "items": [ { "rank": 1, "productId": 3, "productName": "Iced Oat Latte", "score": 0.87, "reason": "..." } ] } ]
```

---

## 8. Caffeine (`caffeine` package) — CUSTOMER

Counts only order items of orders whose payment status is `PAID`, sum of `quantity * item.caffeineMg`,
grouped by the payment's `paidAt` converted to `Asia/Jakarta` date. Not stored separately.
Uses an injectable `java.time.Clock` (so tests can move time).

Daily limit (values in `application.yml` under `app.caffeine`): adult 400, pregnant-or-HIGH 200, under-18 100.
Take the minimum of all defaults that apply (age null = adult). If `dailyCaffeineLimitMg` is set, use
`min(default, personal)`; `limitSource = PERSONAL` only when the personal value is the lower (strictly lower) one.

### GET /api/caffeine
Response `200`:
```json
{
  "timezone": "Asia/Jakarta",
  "today": "2026-12-25",
  "todayMg": 240,
  "dailyLimitMg": 400,
  "limitSource": "ADULT_DEFAULT",
  "remainingMg": 160,
  "percentOfLimit": 60,
  "warningLevel": "NONE",
  "last7Days": [ { "date": "2026-12-19", "totalMg": 0 }, "... 7 entries, oldest first, last = today" ],
  "disclaimer": "General information only, not medical advice."
}
```
`percentOfLimit` = floor(todayMg * 100 / dailyLimitMg) (floor, so 399/400 is 99 and not yet LIMIT_100) (if the limit is 0, `percentOfLimit` is 100: a 0 mg personal limit means no caffeine at all).
`warningLevel`: `LIMIT_100` if percent >= 100, `WARNING_80` if >= 80, else `NONE`.

---

## 9. ML service (`ml-service`, FastAPI, port 8000) — called only by the backend

### GET /health
`200 {"status":"ok","model":"mlp"}`

### POST /predict
Request:
```json
{
  "items": [
    {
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
      "past_orders_same_category": 3
    }
  ]
}
```
Exact features, all numbers, in this order (the ML code keeps this list in one place, `FEATURES`):

| feature | type | range |
|---|---|---|
| `user_age` | int | 1..120 |
| `user_caffeine_sensitivity` | int | 0 = LOW, 1 = MEDIUM, 2 = HIGH |
| `user_sweetness` | int | 1..5 |
| `user_bitterness` | int | 1..5 |
| `user_acidity` | int | 1..5 |
| `user_milkiness` | int | 1..5 |
| `product_sweetness` | int | 1..5 |
| `product_bitterness` | int | 1..5 |
| `product_acidity` | int | 1..5 |
| `product_milkiness` | int | 1..5 |
| `product_caffeine_mg` | int | 0..1000 |
| `product_sugar_g` | int | 0..200 |
| `product_contains_lactose` | int | 0 or 1 |
| `past_orders_this_product` | int | 0..1000 (paid order items of this product, last 30 days, quantity summed) |
| `past_orders_same_category` | int | 0..1000 (same, for all products of the same category) |

No names, emails, user ids or product ids are sent.
Validation: `items` length 1..100; every field required; out of range or extra/missing field -> `422` (FastAPI default error body).

Response `200`:
```json
{ "scores": [0.87], "model": "mlp" }
```
`scores[i]` is for `items[i]`, each a float in [0, 1].

---

## 10. Analytics (`analytics` package) — ADMIN

### GET /api/admin/analytics
Totals only, never health data or customer details.
```json
{
  "totalPaidSalesIdr": 512000,
  "paidOrderCount": 9,
  "salesPerDay": [ { "date": "2026-12-19", "totalIdr": 64000 }, "... 7 entries oldest first, last = today (Asia/Jakarta, by paidAt)" ],
  "topProducts": [ { "productId": 1, "productName": "Caffe Latte", "quantity": 7, "revenueIdr": 224000 } ],
  "paymentsByStatus": { "PENDING": 1, "PAID": 9, "FAILED": 1, "EXPIRED": 0 },
  "recommendationCounts": [ { "productId": 3, "productName": "Iced Oat Latte", "count": 4 } ]
}
```
`topProducts`: top 5 by quantity over PAID orders (all time). `paymentsByStatus` always has all 4 keys.
`recommendationCounts`: all products recommended at least once, count desc.

---

## 11. Seed data (backend start-up)

- Flyway migrations create the schema and the 12 products.
- A Java `CommandLineRunner` (profile not `test`) creates, only if the `users` table is empty:
  admin (`SEED_ADMIN_EMAIL` / `SEED_ADMIN_PASSWORD`, role ADMIN), customer (`SEED_CUSTOMER_EMAIL` / `SEED_CUSTOMER_PASSWORD`,
  role CUSTOMER, complete profile), and ~6 past orders for the customer over the last 6 days with `PAID` payments
  (plus one `FAILED`), so charts are not empty.

---

## 12. Testing notes (backend)
- In MockMvc tests use `TestSupport.realCsrf()` (sends `XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header like a browser),
  not spring-security-test's `csrf()`, which swaps the shared token repository and breaks other tests in the same context.
