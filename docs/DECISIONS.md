# Decisions

Choices made by the master agent where the brief left room. Each with the reason.

1. **Project folder `C:\projects\coffee-health-assistant`.** The starting folder `C:\projects` was not empty
   (other projects), so the project lives in its own subfolder.
2. **Backend host port 8081.** Port 8080 was already used on the computer by another program. The backend still
   listens on 8080 inside Docker; only the host mapping is `127.0.0.1:8081`. The brief says to change the port, not stop programs.
3. **Spring Boot 3.5.x.** start.spring.io now only offers 4.x; the brief requires Spring Boot 3, so the pom uses
   the 3.5 parent and the Maven wrapper copied from Initializr (Maven is not installed on the computer).
4. **Same-origin `/api` proxy instead of CORS.** Vite proxies `/api` in dev; nginx proxies it in Docker. Cookies
   (session + CSRF) work without CORS settings, which keeps security simple.
5. **CSRF via `CookieCsrfTokenRepository.withHttpOnlyFalse()` + plain request handler.** Standard Spring pattern for
   SPAs; the session cookie stays HttpOnly.
6. **Backend tests on H2 (MySQL mode).** Tests must run without Docker. Migrations are written in portable SQL.
   The real app uses MySQL 8 through Flyway.
7. **Mock provider calls the backend's own webhook over HTTP.** That is the closest simulation of a real provider
   (signed request from outside), and it exercises the same verification code.
8. **Lazy payment expiry.** A `PENDING` payment past `expiresAt` becomes `EXPIRED` whenever it is read or used. No
   scheduler needed; the status is always correct when anyone looks at it.
9. **Other customer's order returns 404** (not 403), so ids of other users are not confirmed to exist.
10. **No delete endpoint for products with orders (409).** Products without orders can be deleted; others can only be
    made unavailable.
11. **High sugar = more than 20 g** (configurable `app.health.high-sugar-g`).
12. **Caffeine limit = minimum of all applicable defaults**, then `min(default, personal)`.
13. **QR image generated in the browser** from the fake payload with the small `qrcode` npm package; no image code in the backend.
14. **Charts are plain CSS bars**, no chart library (few libraries).
15. **Preprocessing = own standard scaler saved as JSON** (`artifacts/preprocessing.json`), shared by `train.py` and the
    API. scikit-learn is used only for the logistic-regression baseline and metrics.
16. **Registration logs the user in** immediately (fewer steps for the demo path).
17. **Seed users created by a Java runner** (not SQL) because passwords come from `.env` and must be BCrypt-hashed.
18. **MySQL image `mysql:8.4`** (current MySQL 8 LTS).
19. **Cancel marks a pending payment FAILED.** Otherwise a cancelled order could still be paid and count caffeine.
20. **Merged checkout quantity max 20 per product** (same limit as a single line).
21. **JPA entity `CustomerOrder`** for table `orders`, because `ORDER` is a JPQL keyword.
22. **Secrets have no defaults in `application.yml`.** The backend refuses to start without `PAYMENT_WEBHOOK_SECRET`
    and the seed passwords (they come from `.env`). Tests use their own values in `application-test.yml`.
