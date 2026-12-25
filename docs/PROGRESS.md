# Progress

## Done
- Phase 1 Foundation: folders, `.gitignore`, `.gitattributes`, `.env.example`, `docker-compose.yml`, subagent files, `docs/API_CONTRACT.md`.
- Phase 2 Base:
  - backend: schema (all tables), 12 seed products, security (session + CSRF + BCrypt), auth, profile, seed users. 19 tests pass.
  - frontend: Vite app, api helper, auth context, layout, login/register/profile pages, placeholders, Dockerfile + nginx. Build ok.
  - ml-service: synthetic data, MLP + logistic baseline, FastAPI `/predict`, 21 tests pass.

## In progress
- Phase 2 review.

## Next
- Phase 3 Shop (products admin, cart, orders, simulated QRIS payment + webhook, seed past orders).
- Phase 4 Smart features (recommendations, caffeine, analytics).
- Phase 5 Finish (Docker run, end-to-end path, screenshots, README, push).

## Notes / open issues
- Docker Desktop not running (checked at start and after Phase 2). Docker build/run not verified yet.
- Backend tests: use `TestSupport.realCsrf()`, not `csrf()` (see contract section 12).
