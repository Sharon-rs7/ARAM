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


---

## Update: 23 December 2026 — Deployment Readiness Post-Remediation
- **P0–P7 Code Fixes Applied & Tested:** Java (60/60), Python safety/priority (19/19), Frontend Vitest (2/2), and `npm run build` all pass.
- **Before Opening to Real Citizens:** Confirm removal of `aram-backend/data/aram_db.mv.db` from Git, configure production `.env` secrets on the target VPS, and run `docker compose -f docker-compose.prod.yml up -d --build`.


---

## Final Hosting Blocker Closure (23 December 2026)

### VERIFIED (with command & code evidence)
- **Demo Seeding & Personal Emails Removed (Phase 1.1):** `DataInitializer.java` (`shouldSeedDemoData = seedEnabled && !isProd`, personal emails removed), `LegalAidApplication.java` & `AuthServiceApplication.java` (`@Profile({"dev","demo"})` + `@ConditionalOnProperty(app.seed.enabled=true)`). Proven by `ClaudeRemediationRegressionTest.productionStartOnEmptyDbCreatesNoDefaultUsers`.
- **No Fallback Encryption Keys / Internal Tokens (Phase 1.2):** Removed hardcoded fallbacks in `EncryptionService.java`, `AIClientService.java`, `application.properties`, and `ai-service/app/config.py` (fail-closed regardless of profile).
- **Committed H2 DB & Hero Image Removed (Phase 1.3):** Inspected `aram-backend/data/aram_db.mv.db` (155 synthetic `@aram.ai` users, 8 demo complaints — no real PII). Removed `aram-backend/data/aram_db.mv.db`, `public/assets/cm_vijay_hero.png`, and `public/assets/cm_vijay_hero@2x.png` via `git rm` and ignored `*.mv.db` in `.gitignore`.
- **Crisis Detection & Priority Classification (Phase 2.4):** Whole-word/boundary matching across `emergency_engine.py`, `intent_engine.py`, `intent_classifier.py`, `priority_predictor.py`, `services/priority_predictor.py`, and `FallbackAIAnalysisService.java`. Unseen crisis cases (`"I want to die"`, `"ending my life"`, `"my husband is beating me"`, `"he beats me daily"`, `"நான் தற்கொலை செய்ய நினைக்கிறேன்"`) and non-CRITICAL words (`"diesel"`, `"studies"`, `"skill"`, `"grape"`) verified across all paths.
- **Role-Based Lifecycle Transitions (Phase 2.5):** Enforced in `ComplaintService.validateTransition` and tested in `ClaudeRemediationRegressionTest`.
- **Section 12 Self-Check & Honest Identity (Phase 2.6–2.7):** Added Sec. 12(b), 12(f), 12(g), labeled as self-declared; removed `"Official Grievance & Redressal Registry"` and `"DLSA Accredited"` across English, Tamil, and Hindi in `LanguageContext.jsx` and components.
- **Dark Mode & Contrast (Phase 2.8):** Fixed `@custom-variant dark` + `.dark` / `[data-theme="dark"]` and `ARAMLogo.jsx` contrast.
- **Full Test Suites & Build (Phase 3.10):**
  - Java (`./mvnw.cmd test`): **61 passed, 0 failed, 0 skipped**
  - Python (`pytest tests/ -q`): **210 passed, 0 failed**
  - Frontend (`npx vitest run`): **25 passed (7 files), 0 failed**
  - Production Build (`npm run build`): **Succeeded** (`12.51s`)

### BLOCKED BY CREDENTIALS
- **External Auth & Messaging (Phase 3.13):** Live Email SMTP, SMS (MSG91/Twilio), WhatsApp Business API, and full Google OAuth round-trip lack live credentials in `.env`.

### NEEDS MY ACTION
- **Approve `git push` & Verify CI + Gitleaks (Phase 0 & 3.9):** Local `gitleaks` CLI is not installed; `.github/workflows/ci.yml` includes `gitleaks/gitleaks-action@v2` and will run automatically once you approve `git push`.
- **Existing Deployment Credential Rotation (Phase 1.1–1.2):** On any existing server, disable/re-password previously seeded accounts (`admin@gmail.com`, `superion@gmail.com`, `<district>.admin@gmail.com`, `superadmin@gmail.com`, `advocate@gmail.com`, `officer@gmail.com`, `volunteer@gmail.com`, `<district>.guide1..3@gmail.com`, `citizen@gmail.com`). Note: rotating `APP_ENCRYPTION_KEY` makes previously encrypted PII unreadable unless re-encrypted with the old key first.
- **MySQL Backup & Restore Drill (Phase 3.11):** `mysql`/`mysqldump` CLI is not in local PATH; run a real `mysqldump` + restore test on the target MySQL server before opening to real citizens.
- **Live Browser Role-Based E2E (Phase 3.12):** Run live browser walk-through across Citizen, Guide, Admin, and Super Admin on the target staging/local server.

### FINAL VERDICT: **NO-GO** (Pending Push/CI Gitleaks, MySQL Backup/Restore Drill, and Live Role E2E)
All Phase 1 & 2 code blockers are **VERIFIED closed** locally, but public hosting remains **NO-GO** until the Gitleaks CI run passes after your `git push` approval, the MySQL backup/restore drill is executed, and live browser role E2E is completed.
