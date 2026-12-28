# ARAM – Final Deployment Report

**Date / Time:** `2026-12-28` (`~20:30 IST`, `15:00 UTC`)  
**Branch:** `feature/rbac-case-dispatch` (uncommitted fixes preserved; nothing pushed to GitHub)  
**Target:** Get ARAM deployed today (`28 December 2026`) without sacrificing security, privacy, or honesty.

---

## Executive Achievement Distinction

| Achievement | Status | Exact Reality |
| :--- | :--- | :--- |
| **Hosted (Public URL)** | **PARTIALLY VERIFIED** | `https://aram-lyart.vercel.app` is live (`HTTP 200`, HTTPS active) as a **frontend-only SPA**. Its `/api/*` routes rewrite to `index.html` (`text/html`), so **no live backend or AI service is connected** to the public URL yet. |
| **Functional (End-to-End Full Stack)** | **VERIFIED PASS** | Full-stack local staging is running live right now (`http://127.0.0.1:5173` frontend + `:8082` Spring Boot JAR + `:8000` FastAPI AI + local MongoDB + Gemini + honest BM25 fallback) and passed real browser E2E, API safety matrix, and all automated suites. |
| **Production-Ready (Public Citizen Launch)** | **FAILED** (Gated) | Public full-stack hosting is **BLOCKED BY CREDENTIALS** (no cloud/VPS hosting CLI or credentials in this environment, Docker Desktop daemon not running in this session), plus pending `GEMINI_API_KEY` & HTTPS domain in `.env.production`, semantic RAG rebuild, clean-volume non-root MySQL verification, and legal/DPDP review. |

---

## 1. Deployment Platform & Endpoints

| Environment | Component | URL / Port | Status |
| :--- | :--- | :--- | :--- |
| **Public (Vercel)** | Frontend SPA | `https://aram-lyart.vercel.app` | **PARTIALLY VERIFIED** (`HTTP 200`, HTTPS active; backend **not** wired — `/api/public/metrics` returns `text/html`) |
| **Local Staging (Active)** | Frontend (Vite) | `http://127.0.0.1:5173` | **VERIFIED PASS** (`HTTP 200`, proxies `/api`, `/ws`, `/uploads` → `:8082`, `/telemetry` → `:8000`) |
| **Local Staging (Active)** | Spring Boot Backend JAR | `http://127.0.0.1:8082` | **VERIFIED PASS** (`/api/health` → `{"status":"ok"}`, `/actuator/health` → `{"status":"UP"}`, `dev`/H2 in-memory staging, `APP_SEED_ENABLED=false`) |
| **Local Staging (Active)** | FastAPI AI Service | `http://127.0.0.1:8000` | **VERIFIED PASS** (`/health` → `healthy`, `mongodb: connected`, `gemini: ready`, `retrievalMode: bm25_lexical_fallback`, `documentCount: 100`) |
| **Docker Production Compose** | 6-container stack (`docker-compose.prod.yml`) | Ports `80`, `8082`, `8000` | **PARTIALLY VERIFIED** (`docker compose config --quiet` exit `0`; live rebuild/up blocked because Docker Desktop daemon is stopped in this session) |

### Why Public Full-Stack Hosting Could Not Be Executed Today
- Checked local CLIs: `vercel`, `gh`, `railway`, `render`, `flyctl`, `gcloud`, `aws`, `az`, `cloudflared`, `ngrok` → **all missing** (`docker` and `ssh` present, no `~/.ssh/config`, no connected plugin accounts).
- Docker Desktop daemon (`npipe:////./pipe/dockerDesktopLinuxEngine`) did not start inside this non-interactive session.
- **No purchases, Git pushes, or new cloud accounts were created** (per strict mission rules).

---

## 2. Database & Persistence Configuration

| Store | Staging (Active) | Production Compose (`docker-compose.prod.yml`) | Status |
| :--- | :--- | :--- | :--- |
| **MySQL 8.0** | Local Windows port `3306` listening (not touched to avoid mutating unknown existing data); staging backend uses isolated H2 | `mysql:8.0` with persistent volume `aram_mysql_data`, non-root `aram_user` (`MYSQL_USER`/`MYSQL_PASSWORD`), `ddl-auto=validate`, Flyway enabled | **PARTIALLY VERIFIED** (clean-volume `aram_user` startup test pending Docker) |
| **MongoDB 6.0** | Local Windows `127.0.0.1:27017` connected by `ai-service` (`mongodb: "connected"`) | `mongo:6.0` authenticated, internal bridge network only, `aram_mongo_data` volume, `scripts/mongo-init.js` | **VERIFIED PASS** (live AI connection verified; prod container test pending Docker) |
| **Redis 7** | `in_memory` fallback active in staging (`SPRING_REDIS_ENABLED=false`) | `redis:7-alpine`, `--appendonly yes --requirepass`, `aram_redis_data` volume | **PARTIALLY VERIFIED** |
| **File Uploads** | Local staging dir | Persistent volume `aram_uploads:/app/uploads` (complaint docs protected; only `/uploads/profile/**` public) | **VERIFIED PASS** |
| **Backup Script** | `scripts/backup_database.ps1` hardened (repo-relative path, no hardcoded creds, safe `docker exec -e MYSQL_PWD`, port `8082`) | Ready for cron/scheduled execution | **PARTIALLY VERIFIED** (live `mysqldump` restore drill pending Docker) |

---

## 3. Environment Configuration Status (Zero Secrets Printed)

| Variable / Check | `.env` (Dev/Staging) | `.env.production` | Status |
| :--- | :--- | :--- | :--- |
| `JWT_SECRET` (≥32 chars, non-default) | Set | Strong | **VERIFIED PASS** |
| `APP_ENCRYPTION_KEY` (≥16 chars, non-default) | Set | Strong | **VERIFIED PASS** |
| `INTERNAL_API_TOKEN` == `AI_INTERNAL_TOKEN` (≥32 chars) | Set | Strong & matching | **VERIFIED PASS** |
| `DB_USERNAME` (non-root in prod) | `root` (dev) | Non-root | **VERIFIED PASS** |
| `DB_PASSWORD`, `REDIS_PASSWORD`, `MONGO_PASSWORD` | Set | Set (≥8 chars) | **VERIFIED PASS** |
| `SUPERADMIN_EMAILS` / `SUPERADMIN_PASSWORD` | Set | Set (forced password change on first login) | **VERIFIED PASS** |
| `GOOGLE_CLIENT_ID` == `VITE_GOOGLE_CLIENT_ID` | Set | Matching | **VERIFIED PASS** |
| `APP_MAIL_ENABLED` / SMTP | Enabled | `true` | **VERIFIED PASS** |
| `GEMINI_API_KEY` (server-side only, never `VITE_*`) | Set (`gemini: ready`) | **Missing** | **BLOCKED BY CREDENTIALS** |
| `APP_FRONTEND_URL` / `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | `http://localhost` (must be HTTPS prod domain) | **NEEDS MY APPROVAL** |
| `APP_SMS_PROVIDER` | `MOCK` | `MOCK` (fails closed in `prod`) | **BLOCKED BY CREDENTIALS** |
| `WHATSAPP_ENABLED` | `false` | `false` (fails closed in `prod`) | **BLOCKED BY CREDENTIALS** |
| `DEEPGRAM_API_KEY` (optional STT) | Missing (`disabled`) | Missing | **BLOCKED BY CREDENTIALS** |

---

## 4. Build, Automated Test & Compose Results

| Check | Result | Status |
| :--- | :--- | :--- |
| Spring Boot tests (`.\mvnw.cmd -B test`) | `Tests run: 68, Failures: 0, Errors: 0, Skipped: 0` | **VERIFIED PASS** |
| Spring Boot JAR (`.\mvnw.cmd -B -DskipTests package`) | `aram-backend/target/legal-aid-backend-1.0.0.jar` built in `12.5s` | **VERIFIED PASS** |
| Frontend production build (`npm run build`) | Built cleanly in `33.55s` (`dist/`) | **VERIFIED PASS** |
| Frontend Vitest (`npx vitest run --pool=forks --maxWorkers=2`) | `8/8` files, `26/26` tests passed | **VERIFIED PASS** |
| AI Service pytest (`pytest ai-service/tests/`) | `351 passed, 6 warnings` | **VERIFIED PASS** |
| Dev Compose config (`docker compose config --quiet`) | Exit `0`, zero warnings | **VERIFIED PASS** |
| Prod Compose config (`docker compose -f docker-compose.prod.yml --env-file .env.production config --quiet`) | Exit `0`, zero warnings | **VERIFIED PASS** |
| Frontend `dist/` secret scan | Clean (`sk-` hits verified as Tailwind `mask-*` & `task-${...}`) | **VERIFIED PASS** |

---

## 5. Security Verification (P0)

| Control | Evidence | Status |
| :--- | :--- | :--- |
| No seeded demo/privileged accounts in `prod` | Verified `DataInitializer.java` lines `322–696` strictly gated by `shouldSeedDemoData = seedEnabled && !isProd`; staging ran with `APP_SEED_ENABLED=false` | **VERIFIED PASS** |
| `ProductionSecurityGuard` | Active on `prod`/`production` profiles; tested in `ProductionSecurityGuardTest` | **VERIFIED PASS** |
| SMS & WhatsApp sandbox fail-closed in `prod` | Updated `SmsService.java` & `WhatsAppService.java` to return `false` when in sandbox under `prod`/`production`; unit-tested | **VERIFIED PASS** |
| AI internal token guard | Live unauthenticated `POST http://127.0.0.1:8000/chat/ask` → `HTTP 401` | **VERIFIED PASS** |
| Backend job callback auth | `JobController.java` constant-time token comparison against `INTERNAL_API_TOKEN` | **VERIFIED PASS** |
| RBAC cross-role blocking | Live browser test: `CITIZEN` visiting `/admin/dashboard` & `/super-admin/dashboard` → `403 Access Denied` | **VERIFIED PASS** |
| Public upload privacy | `SecurityConfig.java` & `nginx.conf` expose `/uploads/profile/**` only; complaint docs require auth | **VERIFIED PASS** |
| Secret leakage scan (AI responses & `dist/`) | `secretLeaked=False` across all 9 live AI prompts; `dist/` clean | **VERIFIED PASS** |
| HTTPS on public Vercel URL | `https://aram-lyart.vercel.app` serves over HTTPS | **VERIFIED PASS** |
| HTTPS on public Backend / AI host | Not yet hosted behind TLS reverse proxy | **NEEDS MY APPROVAL** |
| Rotate credentials previously shared in chat | Gmail App Password / Twilio Auth Token (if shared earlier) | **NEEDS MY APPROVAL** |

---

## 6. Live API & Health Responses (Local Staging)

- **`GET http://127.0.0.1:8000/health`** → `HTTP 200`:
  `status: "healthy"`, `pipelineReady: true`, `documentCount: 100`, `loadedDocumentCount: 100`, `indexedChunkCount: 100`, `embeddingAvailable: false`, `embeddingModelState: "not_loaded"`, `hasNonZeroEmbeddings: false`, `retrievalMode: "bm25_lexical_fallback"`, `bm25Indexed: true`, `sourceBreakdown: {"VERIFIED_OFFICIAL_STATUTE":0,"OFFICIAL_GOVERNMENT_GUIDANCE":0,"GENERAL_INFORMATIONAL_TEMPLATE":100,"UNVERIFIED_INFORMATION":0}`, `llm.gemini: "ready"`, `ocr: "loaded"`, `mongodb: "connected"`, `redis: "in_memory"`.
- **`GET http://127.0.0.1:8082/actuator/health`** → `HTTP 200`: `{"status":"UP"}`.
- **`GET http://127.0.0.1:5173/api/health`** → `HTTP 200`: `{"status":"ok","service":"ARAM Legal Aid Backend"}`.
- **`GET http://127.0.0.1:5173/api/public/metrics`** → `HTTP 200`: `{"totalComplaints":0,...}` before test filing → `{"totalComplaints":1,...}` after live filing.
- **`GET https://aram-lyart.vercel.app/api/public/metrics`** → `HTTP 200` **`text/html; charset=utf-8`** (`index.html` SPA rewrite — **not** JSON!).

---

## 7. Rollback Instructions

### Local Staging / Code Changes
1. Stop local staging processes (background daemons for ports `8000`, `8082`, `5173`).
2. All uncommitted edits remain on `feature/rbac-case-dispatch` and can be inspected via `git status` / `git diff` or rolled back per-file with `git checkout -- <file>`.

### Docker Production Stack (Once Deployed)
1. Roll back containers without deleting persistent data volumes:
   ```powershell
   docker compose -f docker-compose.prod.yml --env-file .env.production down
   ```
   *(Never pass `-v`, which would delete MySQL/MongoDB/Redis/uploads volumes.)*
2. Restore MySQL from the latest backup in `backups/` created by `.\scripts\backup_database.ps1` if a migration rollback is required.
3. Restore `ai-service/models/chatbot_retriever.pkl` from `backups/chatbot_retriever.pkl.bak` before any future RAG index rebuild.

---

## 8. Fast Track to Complete Public Full-Stack Hosting Today

1. **Choose/approve hosting** (e.g., existing VPS with Docker + Caddy/Nginx TLS, or Render/Railway for backend + AI + managed MySQL/MongoDB/Redis).
2. **Open Docker Desktop** locally (6–8 GiB RAM recommended) and run:
   ```powershell
   docker compose -f docker-compose.prod.yml --env-file .env.production build --pull
   docker compose -f docker-compose.prod.yml --env-file .env.production up -d
   ```
3. **Wire Vercel frontend to the public backend/AI HTTPS URLs** (`VITE_API_BASE_URL`, `VITE_AUTH_SERVICE_BASE_URL`, `VITE_AI_SERVICE_BASE_URL`, or add rewrites in `vercel.json`) and set `GEMINI_API_KEY`, `APP_FRONTEND_URL`, and `APP_CORS_ALLOWED_ORIGINS` in the backend/AI secret store.
4. **Fix `TrustStrip.jsx` fallback metrics** so missing backend APIs show `"—"` instead of hardcoded `104 / 72 / 32 / 395`.
5. Re-run browser E2E checks against the public HTTPS URL.

See also: [Live Test Report](ARAM_LIVE_TEST_REPORT.md) · [Remaining Limitations](ARAM_REMAINING_LIMITATIONS.md) · [Deployment Checklist](DEPLOYMENT_CHECKLIST.md)
