# ARAM – Railway & Vercel Deployment Blockers & Security Audit

**Date:** `2026-12-28`  
**Audit Basis:** Direct inspection of source code, Dockerfiles, Compose files, properties, and live checks (no secrets printed).

---

## 1. Deployment-Blocking Issues (Fix Before Going Live)

| ID | Blocker | Evidence | Impact | Resolution | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **B1** | **Uncommitted local fixes not yet on GitHub** | `git status` shows 25 modified + 8 untracked files on `feature/rbac-case-dispatch` | Railway builds from GitHub; deploying now would ship older `c2e66cb` without safety/RAG/CPU-PyTorch/SMS-prod-guard fixes | Review, commit, and push approved changes to your target deploy branch | **NEEDS MY APPROVAL** |
| **B2** | **Railway MySQL default user is `root`** | `ProductionSecurityGuard.java:72` aborts startup if `spring.datasource.username` is `root` | `aram-backend` will crash-loop on boot against Railway's default `MYSQLUSER=root` | Create least-privilege `aram_user` on `aram_db` via SQL before starting `aram-backend` | **NEEDS MY APPROVAL** |
| **B3** | **`GEMINI_API_KEY` missing in `.env.production`** | Verified via secret-free check (`GEMINI_API_KEY_SET: FAIL`) | AI service drops to static fallback & disables Vision OCR fallback | Add `GEMINI_API_KEY` directly in Railway `aram-ai` Variables (never in Vercel) | **BLOCKED BY CREDENTIALS** |
| **B4** | **`ai-service/Dockerfile:38` hardcodes `--port 8000`** | `CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]` | If Railway assigns a dynamic `$PORT != 8000`, health checks & private networking fail | **Quick fix:** Set `PORT=8000` in Railway `aram-ai` Variables (and private target port `8000`); later switch CMD to `${PORT:-8000}` | **PARTIALLY VERIFIED** |
| **B5** | **Vercel frontend has no backend connected** | `GET https://aram-lyart.vercel.app/api/public/metrics` returns `200 text/html` (`index.html`) | Public site is frontend-only; login, complaints, and chatbot cannot work online | Configure `VITE_API_BASE_URL`, `VITE_AUTH_SERVICE_BASE_URL`, and `VITE_WS_URL` on Vercel after Railway deploys, then redeploy | **NEEDS MY APPROVAL** |
| **B6** | **`aram-backend` uploads directory is ephemeral without a Volume** | `application-prod.properties:43` (`APP_UPLOAD_DIR=/app/uploads`), `aram-backend/Dockerfile:12` (`USER aram`) | Uploaded citizen evidence & avatars vanish on every redeploy; root-owned volume could block `USER aram` writes | Attach Railway Volume at `/app/uploads` and verify write permissions for `aram` (set `RAILWAY_RUN_UID=0` only if Railway mounts as root) | **NEEDS MY APPROVAL** |
| **B7** | **`.env.production` CORS/Frontend URLs still `http://localhost`** | Secret-free check printed `APP_FRONTEND_URL: http://localhost` | Emails, SMS links, CORS, and WebSockets would break on production domain | Set both to `https://aram-lyart.vercel.app` (plus custom domain if any) | **NEEDS MY APPROVAL** |

---

## 2. Medium-Priority Bugs & Mismatches Found in Source

| ID | Issue | Evidence | Impact | Recommended Fix | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **M1** | **Hardcoded fallback metrics in `TrustStrip.jsx`** | `src/components/common/landing/TrustStrip.jsx:7-12` (`104 / 72 / 32 / 395`) | Live Vercel site shows fake baseline counts when `/api/public/metrics` returns HTML instead of JSON | Render `"—"` / unavailable state when `!metrics.isLive` | **FAILED** |
| **M2** | **`DemoHealthPanel.jsx:45` checks `status === "ok"` instead of `"healthy"`** | `DemoHealthPanel.jsx:45` vs. `ai-service/app/routers/health.py:47` (`"healthy"`) | Health panel always marks AI `"offline"` even when healthy | Accept `status === "healthy" \|\| status === "ok"` (and keep `aram-ai` private) | **FAILED** |
| **M3** | **`GEMINI_MODEL` default mismatch** | `ai-service/llm/gemini_provider.py:29` (`gemini-3.1-flash-lite`) vs. `rag/config.py:38` & `docker-compose.prod.yml:146` (`gemini-1.5-flash`) | Inconsistent model selection depending on code path | Explicitly set `GEMINI_MODEL` in Railway `aram-ai` Variables to an active model enabled on your key | **PARTIALLY VERIFIED** |
| **M4** | **MongoDB default DB name mismatch** | `application.properties:19` (`aram_logs`) vs. `ai-service/app/config.py:10` & `scripts/mongo-init.js:5` (`aram_ai_logs`) | Logs split across two DB names if omitted | Explicitly set `aram_ai_logs` in **both** services | **PARTIALLY VERIFIED** |
| **M5** | **Spring error details exposed by default** | `application.properties:88-89` (`server.error.include-message=always`, `include-binding-errors=always`), not overridden in `application-prod.properties` | May reveal internal validation/exception text in prod API error bodies | Override to `never` or `on_param` in `application-prod.properties` before public launch | **PARTIALLY VERIFIED** |
| **M6** | **Complaint ID display mismatch** | Live E2E test: API returned `ARAM-26-TN-CHE-000001`, `/citizen/history` rendered `ARAM-2026-000001` | Minor citizen tracking confusion | Unify display formatter to show `complaintCustomId` | **PARTIALLY VERIFIED** |
| **M7** | **Language switcher missing on `/` and `/chatbot`; Sign Out stays on `/chatbot`** | Observed in live E2E browser test (`ARAM_LIVE_TEST_REPORT.md`) | Minor UX gap | Add global toggle and post-logout redirect option | **PARTIALLY VERIFIED** |
| **M8** | **Redis env var format** | Both services read `REDIS_HOST`/`REDIS_PORT`/`REDIS_PASSWORD` (not `REDIS_URL`) | Passing only `REDIS_URL` leaves Redis disconnected in `in_memory` mode | Map individual Railway Redis reference variables | **PARTIALLY VERIFIED** |

---

## 3. Security, Privacy & AI Readiness Checklist Before Accepting Real Citizen Data

| Area | Finding / Evidence | Status |
| :--- | :--- | :--- |
| Production Spring profile & guards | `SPRING_PROFILES_ACTIVE=mysql,prod`, `ProductionSecurityGuard.java` enforced | **VERIFIED PASS** |
| No seeded privileged accounts with known passwords | `DataInitializer.java:322-696` strictly gated by `seedEnabled && !isProd`; `APP_SEED_ENABLED=false` | **VERIFIED PASS** |
| Authentication, JWT & token versioning | `SecurityConfig.java` stateless JWT + `V16__add_token_version_to_users.sql` | **VERIFIED PASS** |
| District-based RBAC & cross-role isolation | Live `CITIZEN` → `/admin/dashboard` & `/super-admin/dashboard` returned `403 Access Denied` | **VERIFIED PASS** |
| Upload privacy | Only `/uploads/profile/**` public (`SecurityConfig.java:44`, `WebConfig.java:22`); complaint docs authenticated | **VERIFIED PASS** |
| Internal AI service authentication | Live unauthenticated `POST /chat/ask` → `HTTP 401`; `JobController.java:108` constant-time check | **VERIFIED PASS** |
| Swagger & H2 console disabled in `prod` | `application-prod.properties:21,35-36` + `ProductionSecurityGuard.java:76,79` | **VERIFIED PASS** |
| Secret leakage in frontend bundle & AI replies | `dist/` clean; all 9 live AI prompts had `secretLeaked=False` | **VERIFIED PASS** |
| MongoDB PII logging & DPDP retention | `ai-service/app/main.py:168`, `case_assistant.py:250`, `ContactController.java:78` log full payloads to MongoDB | **NEEDS MY APPROVAL** (review retention/redaction & DPDP compliance) |
| Semantic RAG embeddings & verified statutes | `chatbot_retriever.pkl` has `100 x 384` zero vectors (`GENERAL_INFORMATIONAL_TEMPLATE` only); active mode is honestly `bm25_lexical_fallback` | **PARTIALLY VERIFIED** |
| Live SMS & WhatsApp delivery | `APP_SMS_PROVIDER=MOCK` / `WHATSAPP_ENABLED=false` (both fail closed returning `false` in `prod`) | **BLOCKED BY CREDENTIALS** |
| Rotate credentials previously shared in chat | Gmail App Password / Twilio Auth Token (if previously pasted in chat) | **NEEDS MY APPROVAL** |
| Automated backup & restore drill on Railway MySQL | `scripts/backup_database.ps1` hardened locally; Railway managed backups + restore test needed | **NEEDS MY APPROVAL** |
| AI `google.generativeai` & FastAPI `on_event` deprecations | Warnings observed in pytest (`351 passed, 6 warnings`) | **PARTIALLY VERIFIED** |
