# Progress

## Done
- Phase 1 Foundation: folders, `.gitignore`, `.gitattributes`, `.env.example`, `docker-compose.yml`, subagent files, `docs/API_CONTRACT.md`.
- Phase 2 Base: backend auth/profile/schema/seed/security; frontend base pages; complete ML service. Reviewed; fixes applied.
- Phase 3 Shop: products, orders, simulated QRIS payment + signed webhook, seed orders; frontend shop pages. Reviewed; fixes applied.
- Phase 4 Smart features: recommendations (ML client + health rules), caffeine monitoring, admin analytics, frontend pages. Reviewed; fixes applied.
- Phase 5 Finish:
  - Tests: backend 74 passed (`./mvnw test`), ML 21 passed (`pytest`), frontend build ok.
  - End-to-end run, 2026-12-25, without Docker: private MySQL 8.0.46 on 3307 (data folder outside the repo), backend jar on 8081,
    FastAPI on 8000, Vite on 5173. Checked in the browser (Playwright) and with curl through the Vite proxy:
    register -> profile -> recommendations -> order (browser-sent price ignored) -> simulate payment (PAID via signed webhook)
    -> caffeine 0 -> 128 mg -> admin login -> analytics shows the sale. With the ML service stopped: recommendations 503 in 0.06 s,
    ordering still 201. Register/login redirect bug found and fixed in this run. Pages have no sideways scroll at 360 px.
  - Screenshots in `docs/screenshots/`, README written, final review done.

## Not finished / not verified
- `docker compose up --build` was NOT run. During Phase 4 drive C: ran out of space (0 bytes) while the first ML image was being
  built. After that, Docker Desktop's engine crashed at start (`panic ... SIGBUS` in `AppData/Local/Docker/log/vm/init.log`),
  which points to a damaged Docker data disk. Repairing it ("Troubleshoot -> Clean / Purge data" or "Reset to factory defaults"
  in Docker Desktop) deletes the user's other images, so the agent did not do it.
- To finish the check: repair Docker Desktop, free about 15 GB on C:, then `cp .env.example .env && docker compose up --build`
  and repeat the path above at http://localhost:5173.

## Notes
- Backend tests: use `TestSupport.realCsrf()`, not `csrf()` (contract section 12).
- Recreate the ML venv with `py -3.12 -m venv ml-service/.venv && ml-service/.venv/Scripts/pip install -r ml-service/requirements.txt`.
