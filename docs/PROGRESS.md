# Progress

## Done
- Phase 1 Foundation: folders, `.gitignore`, `.gitattributes`, `.env.example`, `docker-compose.yml`, subagent files, `docs/API_CONTRACT.md`.
- Phase 2 Base: backend auth/profile/schema/seed products/security; frontend base pages; complete ML service. Reviewed, fixes applied in Phase 3.
- Phase 3 Shop: backend products, orders, simulated QRIS payment + signed webhook, seed orders (42 tests pass);
  frontend menu, cart, checkout, payment, orders, admin products/orders. Reviewed, fixes sent with Phase 4.
- Phase 4 frontend: recommendations, caffeine, analytics pages (build ok).

## In progress
- Phase 4 backend: Part A review fixes written (uncompiled), recommendation/caffeine/analytics being built.

## Next
- Phase 4 review, Phase 5: Docker run, end-to-end path, screenshots, README, push.

## Notes / open issues
- 2026-12-25: drive C: ran out of space (0 bytes) during the first ML Docker image build. Build stopped, Docker Desktop
  stopped, regenerable outputs removed (`backend/target`, `frontend/dist`, `ml-service/.venv`). Recreate the venv with
  `py -3.12 -m venv ml-service/.venv && ml-service/.venv/Scripts/pip install -r ml-service/requirements.txt`.
  The full Docker run needs roughly 10-15 GB free.
- Backend tests: use `TestSupport.realCsrf()`, not `csrf()` (contract section 12).
