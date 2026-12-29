# ARAM – Railway Deployment Guide (Step-by-Step)

**Date:** `2026-12-28`  
**Branch:** `feature/rbac-case-dispatch`  
**Scope:** Preparation & inspection guide only. **No Railway services were created, no code was pushed, and no data was modified.**

> **Important Prerequisite Before Deploying from GitHub:**  
> This workspace currently has **uncommitted local fixes** across `ai-service/`, `aram-backend/`, `Dockerfile`, `docker-compose*.yml`, `nginx.conf`, and `scripts/backup_database.ps1` (see `git status`). Railway deploys from the **GitHub branch** you connect, so **commit and push (after your review/approval)** before triggering Railway builds — otherwise Railway will deploy the older `c2e66cb` commit without the emergency-safety, RAG-honesty, CPU-only PyTorch, and SMS/WhatsApp prod-guard fixes.

---

## 1. Architecture Overview (Recommended)

```text
  [ Citizen / Browser ]
            │
            ▼ HTTPS
  [ Vercel Frontend SPA ]  https://aram-lyart.vercel.app
            │
            ├── HTTPS REST (VITE_API_BASE_URL) ──────────┐
            └── WSS WebSocket (VITE_WS_URL) ─────────────┤
                                                         ▼
                                      [ Railway: aram-backend (PUBLIC) ]
                                        Spring Boot 3.3.5 / Java 17
                                        Port: ${PORT:8082}
                                        Health: /actuator/health
                                        Volume: /app/uploads
                                         │        │        │        │
            ┌────────────────────────────┘        │        │        └──────────────────────┐
            ▼ (Private Network)                   ▼        ▼ (Private Network)             ▼ (Private Network)
  [ Railway: aram-ai (PRIVATE) ]        [ MySQL 8.0 ]  [ MongoDB 6+ ]            [ Redis 7 (Recommended) ]
    FastAPI / Python 3.10-slim          aram_db        aram_ai_logs              Pub/Sub, WS tickets,
    Port: 8000 (PORT=8000!)             aram_user      (authenticated)           rate limit, job queue
    Health: /health                     (non-root!)                              & AI chat state
```

> **Legacy `auth-service/` is NOT deployed.** Per `docker-compose.yml:127` and `aram-backend`, unified authentication lives inside `aram-backend`.

---

## 2. Exact Service Build & Runtime Specs

| Service | Repo Directory / Root Dir | Dockerfile | Build Context | Start Command | Internal Port | Health Check | Public Domain? |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`aram-backend`** | `/aram-backend` | `aram-backend/Dockerfile` | `./aram-backend` | `ENTRYPOINT ["sh", "-c", "exec java -Djava.security.egd=file:/dev/./urandom -jar app.jar"]` | `${PORT:-8082}` (`application.properties:2`) | `/actuator/health` | **YES** (required by Vercel) |
| **`aram-ai`** | `/ai-service` | `ai-service/Dockerfile` | `./ai-service` | `uvicorn app.main:app --host 0.0.0.0 --port 8000` *(hardcoded port `8000` — line 38!)* | `8000` (**set `PORT=8000` on Railway!**) | `/health` | **NO** (keep private!) |
| **`mysql`** | Railway Template | Managed | — | Managed MySQL 8.0 | `3306` | Managed | **NO** (private) |
| **`mongodb`** | Railway Template | Managed | — | Managed MongoDB 6+ | `27017` | Managed | **NO** (private) |
| **`redis`** | Railway Template | Managed | — | Managed Redis 7 | `6379` | Managed | **NO** (private) |
| **`frontend`** | `/` (stays on **Vercel**) | Not used on Vercel | `/` | Vite build (`npm run build` → `dist/`) | HTTPS | `/` | **YES** (`https://aram-lyart.vercel.app`) |

### Persistent Storage Requirements
| Service | Mount Path | Purpose | Status |
| :--- | :--- | :--- | :--- |
| `mysql` | Managed volume (`/var/lib/mysql`) | Primary relational data (users, complaints, audit chain, Flyway) | Required |
| `mongodb` | Managed volume (`/data/db`) | AI & verification logs (`aram_ai_logs`) | Required (if `AI_LOGS_MONGODB_ENABLED=true`) |
| `redis` | Managed volume (`/data`) | AOF persistence for queues/state | Recommended |
| `aram-backend` | **Railway Volume → `/app/uploads`** | Citizen uploaded evidence & `/app/uploads/profile` avatars (`application-prod.properties:43`, `aram-backend/Dockerfile:10`) | **Required** (otherwise uploads vanish on redeploy) |
| `aram-ai` | Optional volume → `/app/models` | Only if rebuilding `chatbot_retriever.pkl` inside the container | Optional |

### Estimated Resource Sizing & Cost Considerations (Check Current Railway Pricing)
| Service | Idle RAM (Est.) | Active / Peak RAM | CPU | Notes |
| :--- | ---: | ---: | :--- | :--- |
| `aram-backend` (Spring Boot) | `~400–550 MiB` | `~768 MiB – 1.2 GiB` | `0.5–1 vCPU` | Measured `403–536 MiB` steady-state in `ARAM_DOCKER_HEALTH_REPORT.md` |
| `aram-ai` (FastAPI, CPU-only PyTorch, lazy embeddings) | `~350–600 MiB` | `~1.5 – 2.5 GiB` (OCR/Whisper/embeddings) | `1–2 vCPU` | Previous `14.6 GB` image had CUDA+TF; updated Dockerfile strips TF/Keras & uses `torch==2.5.1+cpu` |
| `mysql` | `~200–450 MiB` | `~512 MiB – 1 GiB` | `0.5 vCPU` | Measured `191–431 MiB` locally |
| `mongodb` | `~150–330 MiB` | `~512 MiB` | `0.25–0.5 vCPU` | Measured `152–326 MiB` locally |
| `redis` | `~12–30 MiB` | `~64–128 MiB` | `0.25 vCPU` | Measured `10–12 MiB` locally |
| **Total Estimate** | **`~1.1 – 1.9 GiB`** | **`~3.3 – 5.3 GiB`** | **`2.5–4 vCPU`** | Use **usage-based Railway Hobby/Pro plan**; verify current per-GB RAM/CPU rates in Railway Billing before launching. |

---

## 3. Exact Railway Service Creation Order (Beginner-Friendly)

### Step 1 — Create Railway Project & Databases First
1. Log into Railway → **New Project** → **Empty Project** → name it `aram-production`.
2. Add **MySQL** (`+ New` → **Database** → **Add MySQL**).
   - **Critical (`ProductionSecurityGuard.java:72`):** Railway's default MySQL user is `root`, which ARAM **intentionally rejects** in `prod` profile!
   - Open the MySQL service **Data / Query** tab (or connect via Railway CLI/DB client) and create a dedicated least-privilege database & user:
     ```sql
     CREATE DATABASE IF NOT EXISTS aram_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
     CREATE USER 'aram_user'@'%' IDENTIFIED BY '<STRONG_UNIQUE_PASSWORD>';
     GRANT ALL PRIVILEGES ON aram_db.* TO 'aram_user'@'%';
     FLUSH PRIVILEGES;
     ```
   - *(Flyway requires DDL privileges on `aram_db` to apply `V1`–`V14`, `V16`–`V18`.)*
3. Add **MongoDB** (`+ New` → **Database** → **Add MongoDB**).
   - Confirm it provides an **authenticated** connection string containing `@` and a non-localhost host (required by `ai-service/app/config.py:42-45` and `ProductionSecurityGuard.java:101-106`).
   - Database name to use consistently across **both** services: **`aram_ai_logs`**.
4. Add **Redis** (`+ New` → **Database** → **Add Redis**).
   - Strongly recommended so WebSocket notifications (`aram_notifications`), chat state, rate limiting, WS tickets, and async OCR/job queues (`aram_jobs_queue`) work properly.
   - *(Note: Neither Spring Boot nor FastAPI crashes if Redis is disabled; see `ARAM_RAILWAY_ENVIRONMENT_MAP.md`.)*

### Step 2 — Deploy `aram-ai` (FastAPI AI Microservice — Private Only!)
1. `+ New` → **GitHub Repo** → select `Sharon-rs7/ARAM`.
2. In service **Settings**:
   - **Service Name:** `aram-ai`
   - **Source → Root Directory:** `ai-service`
   - **Build → Builder:** `Dockerfile` (`ai-service/Dockerfile`)
   - **Networking → Public Networking:** **Leave OFF (private only!)**
   - **Deploy → Healthcheck Path:** `/health`
   - **Deploy → Healthcheck Timeout:** `180` seconds *(gives safe cold-start headroom)*
3. In **Variables**, add all variables from **Table 2 (`FastAPI AI Service`)** in [ARAM_RAILWAY_ENVIRONMENT_MAP.md](ARAM_RAILWAY_ENVIRONMENT_MAP.md), including:
   - **`PORT=8000`** *(mandatory because `ai-service/Dockerfile:38` binds `--port 8000`)*
   - **`ENVIRONMENT=production`**
   - **`INTERNAL_API_TOKEN`** *(unique 32+ char secret — MUST match `aram-backend`!)*
   - **`MONGO_URI`**, **`MONGODB_DATABASE=aram_ai_logs`**
   - **`REDIS_HOST`**, **`REDIS_PORT`**, **`REDIS_PASSWORD`** *(reference Railway Redis service variables — NOT `REDIS_URL`!)*
   - **`GEMINI_API_KEY`** *(your server-side key)* and **`GEMINI_MODEL`** *(explicitly set to a model valid on your key, e.g. `gemini-1.5-flash` or `gemini-2.0-flash` — see conflict note in Blockers report!)*
4. Deploy and wait until **Deploy Logs** show Uvicorn listening on `0.0.0.0:8000` and healthcheck `/health` passes.
5. Note the service's **Private Networking DNS** (e.g., `aram-ai.railway.internal`).

### Step 3 — Deploy `aram-backend` (Spring Boot API — Public Domain!)
1. `+ New` → **GitHub Repo** → select `Sharon-rs7/ARAM`.
2. In service **Settings**:
   - **Service Name:** `aram-backend`
   - **Source → Root Directory:** `aram-backend`
   - **Build → Builder:** `Dockerfile` (`aram-backend/Dockerfile`)
   - **Deploy → Healthcheck Path:** `/actuator/health`
   - **Deploy → Healthcheck Timeout:** `180` seconds
3. **Attach Persistent Volume:**
   - Click `aram-backend` → **Volumes** → **Add Volume** → Mount Path: **`/app/uploads`**.
   - **Important Permission Check:** `aram-backend/Dockerfile:12` runs as non-root `USER aram`. On Railway, verify in logs/shell that `/app/uploads` and `/app/uploads/profile` are writable by `aram` (if Railway mounts the volume owned by `root`, set `RAILWAY_RUN_UID=0` temporarily or initialize ownership — **do not** leave uploads failing with `AccessDeniedException`).
4. In **Variables**, add all variables from **Table 1 (`Spring Boot Backend`)** in [ARAM_RAILWAY_ENVIRONMENT_MAP.md](ARAM_RAILWAY_ENVIRONMENT_MAP.md), including:
   - **`SPRING_PROFILES_ACTIVE=mysql,prod`**
   - **`APP_SEED_ENABLED=false`** *(mandatory — `ProductionSecurityGuard` blocks `true`!)*
   - **`DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/aram_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata`** *(avoid `createDatabaseIfNotExist=true` if `aram_user` lacks global CREATE privileges — internal Railway network is private)*
   - **`DB_USERNAME=aram_user`**, **`DB_PASSWORD=<same password you created in Step 1>`**
   - **`AI_SERVICE_URL=http://aram-ai.railway.internal:8000`** *(private network!)*
   - **`INTERNAL_API_TOKEN`** *(exact same 32+ char secret as `aram-ai`!)*
   - **`SPRING_DATA_MONGODB_URI`** & **`MONGO_URI`** (both pointing to authenticated Railway MongoDB `/aram_ai_logs`)
   - **`SPRING_REDIS_ENABLED=true`**, **`REDIS_HOST`**, **`REDIS_PORT`**, **`REDIS_PASSWORD`**
   - **`JWT_SECRET`**, **`APP_ENCRYPTION_KEY`**
   - **`APP_FRONTEND_URL=https://aram-lyart.vercel.app`**
   - **`APP_CORS_ALLOWED_ORIGINS=https://aram-lyart.vercel.app`** *(comma-separated if adding a custom domain)*
   - **`SUPERADMIN_EMAILS`**, **`SUPERADMIN_PASSWORD`** *(forced password change on first login)*
5. Deploy and verify **Deploy Logs** show:
   - Flyway applying **17 migrations** (`V1`–`V14`, `V16`–`V18`; note `V15` does not exist — normal!)
   - `ProductionSecurityGuard` passing with zero violations
   - `Started LegalAidApplication`

### Step 4 — Generate Public Domain for `aram-backend`
1. `aram-backend` → **Settings → Networking → Public Networking → Generate Domain**.
2. Railway assigns an HTTPS domain (e.g., `aram-backend-production.up.railway.app` — TLS/HTTPS automatic!).
3. Verify externally:
   - `GET https://<your-railway-backend-domain>/api/health` → `{"status":"ok","service":"ARAM Legal Aid Backend"}`
   - `GET https://<your-railway-backend-domain>/actuator/health` → `{"status":"UP"}`
   - `GET https://<your-railway-backend-domain>/api/public/metrics` → live JSON (NOT HTML!)

### Step 5 — Connect Vercel Frontend & Redeploy
Follow [ARAM_VERCEL_CONNECTION_GUIDE.md](ARAM_VERCEL_CONNECTION_GUIDE.md) to configure `VITE_API_BASE_URL`, `VITE_AUTH_SERVICE_BASE_URL`, `VITE_WS_URL`, `VITE_GOOGLE_CLIENT_ID`, `VITE_SUPPORT_EMAIL`, and `VITE_USE_MOCKS=false`, then trigger a Vercel Production redeploy.

### Step 6 — End-to-End Verification Checklist
1. Open `https://aram-lyart.vercel.app/` → verify Network tab shows `GET https://<railway-backend>/api/public/metrics` returning `200 application/json` (NOT `text/html`).
2. Test Google Sign-In (confirm `https://aram-lyart.vercel.app` is added to Google Cloud Console **Authorized JavaScript Origins**).
3. Register synthetic citizen → Login → Submit complaint → Reload `/citizen/history` → Confirm DB persistence.
4. Open `/chatbot` → Test legal query (honest `"Informational Template"` label) + crisis test (`181`/`112` immediate helplines).
5. Upload a test PDF/image → Redeploy `aram-backend` → Confirm uploaded file still downloads (proves `/app/uploads` Railway Volume works!).
6. Verify WebSocket connection (`wss://<railway-backend>/ws/updates?ticket=...`) stays connected in DevTools.
7. Verify cross-role RBAC (`CITIZEN` blocked from `/admin/dashboard` & `/super-admin/dashboard` with `403`).
8. Verify logs show **no** Swagger/H2 exposure and **no** secrets printed.
9. Take an initial MySQL backup / snapshot and verify restore procedure.

---

## 4. Compatibility Verification Status Summary

| Item | Evidence | Status |
| :--- | :--- | :--- |
| `aram-backend` Dockerfile & `PORT` handling | `aram-backend/Dockerfile`, `application.properties:2` (`${PORT:${SERVER_PORT:8082}}`) | **VERIFIED PASS** |
| `ai-service` Dockerfile CPU-only PyTorch & lazy embeddings | `ai-service/Dockerfile:6-26`, `embedding_service.py` | **PARTIALLY VERIFIED** (hardcoded `--port 8000` on line 38; image rebuild not yet run after Docker stopped) |
| Flyway migrations (`V1`–`V14`, `V16`–`V18`) | 17 SQL files in `aram-backend/src/main/resources/db/migration/` | **VERIFIED PASS** (ran cleanly in prior MySQL dev verification; clean-volume `aram_user` test pending) |
| Private networking compatibility | `AI_SERVICE_URL` → `http://aram-ai.railway.internal:8000` | **VERIFIED PASS** |
| Vercel SPA → Railway API routing | `src/services/api.js:10-20`, `NotificationContext.jsx:158-159` | **VERIFIED PASS** |
| Live Railway deployment | Preparation only — not executed | **NEEDS MY APPROVAL** |
