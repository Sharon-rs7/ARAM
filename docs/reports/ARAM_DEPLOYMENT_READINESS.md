# ARAM Legal Aid Platform — Deployment Readiness Report

## 1. Current Production-Readiness Verdict: **NOT READY FOR INDEPENDENT PRODUCTION DEPLOYMENT (INFRASTRUCTURE & AUTHENTICATED DB RUNTIME UNVERIFIED ON LOCAL HOST)**

All **P0 application-layer security backdoors**, **multi-tenant RBAC/IDOR gaps**, **AI grounding/auth fail-open bugs**, **single-use WebSocket tickets**, **AI circuit breaking**, **Swagger lockout**, **fail-closed `ProductionSecurityGuard`**, and **Vitest/CI regressions (`48/48` backend, `80/80` AI, `23/23` frontend)** were fixed and verified in code. However, `docker` is not installed and remote/containerized MySQL & authenticated MongoDB credentials are `UNSET` on this host; see [ARAM_INDEPENDENT_DEPLOYMENT_VERIFICATION.md](file:///e:/ARAM-main/docs/reports/ARAM_INDEPENDENT_DEPLOYMENT_VERIFICATION.md).

---

## 2. Container, Nginx & Environment Configuration Changes Applied
- [docker-compose.yml](file:///e:/ARAM-main/docker-compose.yml):
  - Removed legacy uncompilable `auth-service` container & dependencies from runtime stack.
  - Added `SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE:-prod,mysql}`, unified `INTERNAL_API_TOKEN`/`AI_SERVICE_INTERNAL_TOKEN`, `MONGODB_DATABASE`, `ENVIRONMENT=production`, `BACKEND_URL=http://core-backend:8082`, and `core-backend` network alias matching Nginx.
  - Wired `VITE_API_BASE_URL`, `VITE_AUTH_SERVICE_BASE_URL`, `VITE_AI_SERVICE_BASE_URL`, `VITE_USE_MOCKS` as Vite build `args`.
- [docker-compose.prod.yml](file:///e:/ARAM-main/docker-compose.prod.yml):
  - Removed `auth-service` service & `depends_on`.
  - Changed `SPRING_PROFILES_ACTIVE` from `mysql` to `prod,mysql`.
  - Added `INTERNAL_API_TOKEN`, `AI_SERVICE_INTERNAL_TOKEN`, `ENVIRONMENT: production`, `BACKEND_URL: http://core-backend:8082`, standardized `aram_ai_logs` DB name, and moved `VITE_*` vars into Docker `build.args`.
- [Dockerfile](file:///e:/ARAM-main/Dockerfile), [aram-backend/Dockerfile](file:///e:/ARAM-main/aram-backend/Dockerfile), [ai-service/Dockerfile](file:///e:/ARAM-main/ai-service/Dockerfile):
  - Added Vite `ARG`/`ENV` build-time variables to frontend Dockerfile.
  - Configured non-root users (`aram`) in backend and AI Dockerfiles.
- [nginx.conf](file:///e:/ARAM-main/nginx.conf):
  - Added `client_max_body_size 25M;` and security headers (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`).
  - Restricted `/uploads/` proxy strictly to `/uploads/profile/` public avatars so private complaint evidence cannot be fetched without `/api/documents/**` JWT auth.
- `.dockerignore` & `.gitignore`: Created root/backend/AI `.dockerignore` files and added `backups/`, `*.sql`, `.env.*` (`!.env*.example`) to `.gitignore`.
- [package.json](file:///e:/ARAM-main/package.json) & [ai-service/requirements.txt](file:///e:/ARAM-main/ai-service/requirements.txt): Pinned `"recharts": "^3.9.0"`; added missing runtime dependencies (`httpx`, `requests`, `pypdf`, `pytest`).
- Windows launch scripts ([start_ai.bat](file:///e:/ARAM-main/start_ai.bat), [start_backend.bat](file:///e:/ARAM-main/start_backend.bat), [start_frontend.bat](file:///e:/ARAM-main/start_frontend.bat), [start_all.bat](file:///e:/ARAM-main/start_all.bat)): Replaced hardcoded developer directory `E:\OurAram\My-aram-app` with portable `%~dp0`.

---

## 3. Pre-Launch Production Checklist (Operator Actions Required)
1. **Provision Secret `.env`:** Generate strong unique values (no defaults!) for `JWT_SECRET`, `APP_ENCRYPTION_KEY`, `INTERNAL_API_TOKEN` / `AI_INTERNAL_TOKEN`, `DB_ROOT_PASSWORD`, `DB_PASSWORD`, `REDIS_PASSWORD`, `GEMINI_API_KEY`, `DEEPGRAM_API_KEY`, and `SMTP_*`.
2. **Database Authentication & Network Isolation:** Restrict MySQL (`3306`), MongoDB (`27017`), and Redis (`6379`) off public `0.0.0.0` host port bindings and enable MongoDB authentication.
3. **TLS Termination & Domain CORS:** Put HTTPS TLS reverse proxy in front of Nginx and configure `APP_CORS_ALLOWED_ORIGINS` strictly to production domains.
4. **Heavy AI Packages (If Semantic RAG & Local Whisper/EasyOCR Needed):** Install `sentence-transformers` + full statutory corpus index (rather than 100-chunk template BM25 fallback) in production GPU/CPU build.
5. **User-Approved Cleanup (`BLOCKED — AWAITING USER APPROVAL`):**
   - Delete or encrypt/purge [backups/aram_db_snapshot_20260916_111104.json](file:///e:/ARAM-main/backups/aram_db_snapshot_20260916_111104.json).
   - Permanently delete obsolete [auth-service/](file:///e:/ARAM-main/auth-service) folder.
   - Review/approve additive schema fixes for historical Flyway `V4`/`V7`/`V9`/`V13`/`V15` constraints.
6. **Rollback Procedure:** Tag Docker image digests per release (`core-backend`, `ai-service`, `frontend`), take automated MySQL + MongoDB snapshots prior to `docker compose up -d`, and keep `V16__add_token_version_to_users.sql` backward-compatible for rollbacks.


---
## 4. Final Hosting Assessment Cross-Reference (`2026-12-22`)
- Consolidated 17-section hosting review written to [ARAM_FINAL_HOSTING_READINESS_REPORT.md](file:///e:/ARAM-main/docs/reports/ARAM_FINAL_HOSTING_READINESS_REPORT.md).
- Updated verification scorecard: **52/52** Maven, **80/80** AI pytest (`pip check` clean), **23/23** Vitest (`6/6` files), `vite build` clean (`2459` modules).
- Final verdict remains **`NOT READY — BLOCKING ISSUES REMAIN`** until live MySQL/MongoDB/Redis hosts, external OAuth/SMTP/SMS/WhatsApp credentials, Docker container build/persistence verification, stateful 2FA/device-session controls, and user-approved snapshot/folder cleanups are completed.
- **SOP Matrix & Blockers (`2026-12-22`):** See [ARAM_SOP_COMPLIANCE_MATRIX.md](file:///e:/ARAM-main/docs/reports/ARAM_SOP_COMPLIANCE_MATRIX.md) and [ARAM_FINAL_BLOCKER_REGISTER.md](file:///e:/ARAM-main/docs/reports/ARAM_FINAL_BLOCKER_REGISTER.md). Latest counts: **`55/55` Maven**, **`81/81` Pytest**, **`23/23` Vitest**, **`vite build` (`2459` modules)**. **21** obsolete `.bat`/script/report files removed.
