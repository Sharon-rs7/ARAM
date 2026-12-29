# ARAM – Docker Stack Health Verification & Safe Configuration Report

**Date:** 2026-12-28  
**Environment:** Local Windows Docker Desktop (`29.10.2`, Compose `v5.8.1`, WSL2 `docker-desktop`, `linux/x86_64`, `overlayfs`)  
**Host Resources:** `8 CPUs`, `~3.70 GiB RAM` allocated to Docker (`3,969,544,192` bytes), `C:` free `21.1 GB` (was `26.5 GB` initially), `E:` free `405.2 GB`  
**Overall Development Stack Status:** **PARTIALLY VERIFIED** (all 6 dev containers operational, healthy/responding with `Restarts=0`, inter-service communication verified; AI dense-embedding model fails to load due to Keras 3 incompatibility and production blockers remain documented below).

> No deployments, pushes, volume deletions, DB resets, credential rotations, destructive migrations, or Docker cache/image pruning were performed. No secret values are included in this report.

---

## 1. Status Summary (Before vs. After)

| Service / Container | Port | Before | After | Restarts (Before → After) | OOMKilled | RAM (Steady-State) | Status |
|---|---|---|---|---:|---|---:|---|
| `aram-mysql` | `3307:3306` | Up (`healthy`) | Up (`healthy`) | `0 → 0` | `false` | `430.6 MiB` (`11.38%`) | **VERIFIED PASS** |
| `aram-mongodb` | `27018:27017` | Up (`healthy`) | Up (`healthy`) | `0 → 0` | `false` | `326.2 MiB` (`8.62%`) | **VERIFIED PASS** |
| `aram-redis` | `6379:6379` | Up (`healthy`) | Up (`healthy`) | `0 → 0` | `false` | `10.01 MiB` (`0.26%`) | **VERIFIED PASS** |
| `aram-core-backend` | `8082:8082` | Up, crashing in loop (`8082` closed) | Up (`8082` `/api/health` & `/actuator/health` 200) | `3 → 0` (recreated) | `false` | `536.4 MiB` (`14.17%`) | **VERIFIED PASS** |
| `aram-ai-service` | `8000:8000` | Up (`unhealthy`, cold-starting) | Up (`healthy`, `/health` 200) | `0 → 0` | `false` | `879.0 MiB` (`23.22%`) | **PARTIALLY VERIFIED** |
| `aram-frontend` | `5173:80` | Up (`200 OK`, build args dropped) | Up (`200 OK`, rebuilt with build args) | `0 → 0` (rebuilt) | `false` | `8.72 MiB` (`0.23%`) | **VERIFIED PASS** |

**Total steady-state container RAM:** `~2.19 GiB / 3.70 GiB` (`~59.2%`).

---

## 2. Initial Problems & Root Causes

### 2.1 `aram-core-backend` Crash-Restart Loop (FAILED → RESOLVED)
- **Symptom:** Port `8082` refused/closed connections; container reached `Restarts=3`, spiking CPU (`~225%–382%`) and starving other containers.
- **Root Cause:** `docker-compose.yml` defaulted `SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE:-mysql,prod}`, while `.env` sets `DB_USERNAME=root` and the existing `aram-mysql` volume only has `root@%` and `root@localhost` (no `aram_user`). `ProductionSecurityGuard.java` (active under `prod`/`production`) intentionally aborts startup with:
  ```text
  java.lang.IllegalStateException: Production startup aborted due to insecure/local configuration:
  spring.datasource.username must use a least-privilege non-root account in production
  ```
- **Safe Fix:** Changed `docker-compose.yml` default profile from `mysql,prod` to `mysql`, and explicitly set `APP_SEED_ENABLED=false`, `SPRING_H2_CONSOLE_ENABLED=false`, and `SPRINGDOC_SWAGGER_UI_ENABLED=false`. `ProductionSecurityGuard.java` was **not** weakened or modified and remains enforced for `prod`/`production`. Required secrets in `docker-compose.yml` remain fail-fast (`:?must be set`).

### 2.2 `aram-ai-service` Unhealthy / Very Slow Cold Start (FAILED → PARTIALLY VERIFIED)
- **Symptom:** `aram-ai-service` remained `unhealthy` with failing streak `10+` (`ConnectionRefusedError` on `localhost:8000/health`).
- **Root Causes (2 distinct issues found):**
  1. **Eager heavy ML import + CPU contention:** `ai-service/app/services/embedding_service.py` calls `self._load_model()` at **module import time** (lines 9 & 48). Because `app/main.py` imports `health_router` which imports `embedding_service`, Python eagerly imports `sentence_transformers` → `transformers` → `tensorflow` + `keras` before Uvicorn binds port `8000`. Under `3.70 GiB RAM` and `aram-core-backend` burning CPU in its crash loop, cold startup took **~7.5 minutes** (`08:01:54Z` start → `08:09:56Z` Uvicorn listening):
     - `08:03:09Z` – `onnxruntime` GPU discovery warning (normal on CPU-only WSL2)
     - `08:07:16Z` – TensorFlow oneDNN initialization
     - `08:07:22Z–08:07:45Z` – CUDA stub/cuFFT/cuDNN/cuBLAS/CPU feature guard logs
     - `~08:09Z` – Uvicorn bound `0.0.0.0:8000`; Docker health check transitioned to **`healthy`**.
  2. **Keras 3 vs. `transformers` incompatibility (non-fatal fallback):** Inside the running image, `SentenceTransformer('paraphrase-multilingual-MiniLM-L12-v2')` fails to load with:
     ```text
     [EMBEDDINGS WARNING] Could not load SentenceTransformer: Your currently installed version of Keras is Keras 3,
     but this is not yet supported in Transformers. Please install the backwards-compatible tf-keras package
     with `pip install tf-keras`.
     ```
     The service gracefully degrades to `"fallback"` mode (zero-vector fallback) and still reports `rag.ready: true` (BM25 + vector store from `/app/models/chatbot_retriever.pkl`), `mongodb: connected`, `redis: connected`, `gemini: ready`, `ocr: loaded`, and `whisper: loaded`.
  3. **Health-check grace period too short:** `docker-compose.yml` had `start_period: 15s`, and `docker-compose.prod.yml` omitted `start_period` entirely.
- **Additional Non-Fatal Warnings Observed in `aram-ai-service` Logs:**
  - Missing optional model files in `/app/models/`: `category_model.onnx`, `priority_model.onnx`, `authority_model.onnx`, `volunteer_ranking_model.onnx`, `document_model.pkl`, `vectorizer.pkl`.
  - Deprecation notice for `google.generativeai` SDK and Python 3.10 support in `google.api_core`.
- **Action Taken:** Adjusted health-check timing in both `docker-compose.yml` and `docker-compose.prod.yml` (`interval: 15s`, `timeout: 5s`, `retries: 6`, `start_period: 120s`). Did **not** modify `requirements.txt` or rebuild the `14.6 GB` `aram-main-ai-service:latest` image without approval due to `C:` disk constraints.

### 2.3 Frontend Build Arguments Silently Dropped (FAILED → RESOLVED)
- **Root Cause:** `docker-compose.yml` passed `VITE_GOOGLE_CLIENT_ID`, and `docker-compose.prod.yml` passed `VITE_GOOGLE_CLIENT_ID` and `VITE_SUPPORT_EMAIL`, but root `Dockerfile` did not declare them as `ARG`/`ENV`.
- **Safe Fix:** Added `ARG`/`ENV` declarations for `VITE_GOOGLE_CLIENT_ID` and `VITE_SUPPORT_EMAIL` (public client config only; no API keys) in `Dockerfile`, added `VITE_SUPPORT_EMAIL` build arg to `docker-compose.yml`, and rebuilt/restarted `aram-frontend`.

### 2.4 Obsolete Compose `version` Attribute (WARNING → RESOLVED)
- Removed `version: '3.8'` from both `docker-compose.yml` and `docker-compose.prod.yml`. Both now validate with exit code `0` and **zero warnings**.

### 2.5 Production `GEMINI_API_KEY` Assessment
- `ai-service/llm/gemini_provider.py` and `llm_router.py` default both primary and fallback LLM providers to `gemini`. Without `GEMINI_API_KEY`, the app does **not** crash — it falls back to `_build_conversational_fallback` / static guidance (and disables Gemini OCR fallback).
- `docker-compose.prod.yml` already passes `GEMINI_API_KEY: ${GEMINI_API_KEY:-}` **server-side to `ai-service` only** (never to Vite).
- `.env.production` currently **omits** `GEMINI_API_KEY` (whereas `.env` has it set, and `/health` in dev confirms `"gemini": "ready"`). No secrets were copied automatically.

---

## 3. Files Modified & Exact Changes

Existing pre-session uncommitted changes were preserved (`3307:3306`, `27018:27017`, `core-backend` alias in `docker-compose.yml`; `SUPERADMIN_EMAILS`/`SUPERADMIN_PASSWORD` in `docker-compose.prod.yml`).

### `Dockerfile`
Added build args and environment variables in the `build` stage:
```dockerfile
ARG VITE_GOOGLE_CLIENT_ID=""
ARG VITE_SUPPORT_EMAIL=""
ENV VITE_GOOGLE_CLIENT_ID=$VITE_GOOGLE_CLIENT_ID
ENV VITE_SUPPORT_EMAIL=$VITE_SUPPORT_EMAIL
```

### `docker-compose.yml`
- Removed `version: '3.8'`.
- `ai-service.healthcheck`: changed `interval: 10s → 15s`, `retries: 5 → 6`, `start_period: 15s → 120s`.
- `aram-backend.environment`:
  - `SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE:-mysql}` (was `mysql,prod`)
  - Added `APP_SEED_ENABLED=${APP_SEED_ENABLED:-false}`
  - Added `SPRING_H2_CONSOLE_ENABLED=${SPRING_H2_CONSOLE_ENABLED:-false}`
  - Added `SPRINGDOC_SWAGGER_UI_ENABLED=${SPRINGDOC_SWAGGER_UI_ENABLED:-false}`
- `frontend.build.args`: added `VITE_SUPPORT_EMAIL: ${VITE_SUPPORT_EMAIL:-ouraramsupport@gmail.com}`.

### `docker-compose.prod.yml`
- Removed `version: '3.8'`.
- `ai-service.healthcheck`: changed `interval: 10s → 15s`, `retries: 5 → 6`, added `start_period: 120s`.

---

## 4. Commands Executed & Verification Results

| Check | Status | Actual Output / Result |
|---|---|---|
| `docker compose config --quiet` | **VERIFIED PASS** | Exit `0`, zero warnings |
| `docker compose -f docker-compose.prod.yml --env-file .env.production config --quiet` | **VERIFIED PASS** | Exit `0`, zero warnings |
| `docker compose up -d --no-deps aram-backend` | **VERIFIED PASS** | Exit `0`; `Started LegalAidApplication in 83.627 seconds`, `Restarts=0` |
| `docker compose up -d --no-deps --build frontend` | **VERIFIED PASS** | Exit `0`; Vite built in `20.34s`, container restarted cleanly |
| `GET http://localhost:5173/` | **VERIFIED PASS** | `200 OK` (HTML served) |
| `GET http://localhost:8082/api/health` | **VERIFIED PASS** | `200 {"status":"ok","service":"ARAM Legal Aid Backend"}` |
| `GET http://localhost:8082/actuator/health` | **VERIFIED PASS** | `200 {"status":"UP"}` |
| `GET http://localhost:8000/health` | **VERIFIED PASS** | `200` (`status: "healthy"`, `rag.ready: true`, `gemini: "ready"`, `mongodb: "connected"`, `redis: "connected"`, `ocr: "loaded"`, `whisper: "loaded"`) |
| `GET http://localhost:5173/api/health` (nginx → backend) | **VERIFIED PASS** | `200 {"status":"ok","service":"ARAM Legal Aid Backend"}` |
| `GET http://localhost:5173/ai-api/health` (nginx → AI) | **VERIFIED PASS** | `200` (`status: "healthy"`) |
| Backend → AI (`http://ai-service:8000/health` inside `aram-core-backend`) | **VERIFIED PASS** | `200` JSON response |
| AI → Backend (`http://core-backend:8082/api/health` inside `aram-ai-service`) | **VERIFIED PASS** | `200 {"status":"ok","service":"ARAM Legal Aid Backend"}` |
| Frontend → Backend & AI internal DNS | **VERIFIED PASS** | Both returned `200` JSON responses |
| MySQL Flyway verification | **VERIFIED PASS** | `18` migrations with `success=1`; latest: `v18 add case assignment workflow fields` |
| MongoDB ping | **VERIFIED PASS** | `db.adminCommand({ping:1}).ok` → `1` |
| Redis ping | **VERIFIED PASS** | `redis-cli PING` → `PONG` |
| AI internal token auth guard (`POST /chat/ask` unauthenticated) | **VERIFIED PASS** | HTTP `401` |
| Backend runtime security flags (`printenv`) | **VERIFIED PASS** | `SPRING_PROFILES_ACTIVE=mysql`, `APP_SEED_ENABLED=false`, `SPRING_H2_CONSOLE_ENABLED=false`, `SPRINGDOC_SWAGGER_UI_ENABLED=false` |
| Frontend build args & secret-leak scan | **VERIFIED PASS** | `VITE_SUPPORT_EMAIL` present (`ouraramsupport@gmail.com`), `GOOGLE_CLIENT_ID_BAKED=TRUE`, `CLEAN_NO_SECRETS_FOUND` (`GEMINI_API_KEY`, `INTERNAL_API_TOKEN`, `JWT_SECRET`, `APP_ENCRYPTION_KEY`, `AIzaSy`) |
| Container restart & OOM check | **VERIFIED PASS** | All 6 containers: `Restarts=0`, `OOMKilled=false` |

---

## 5. Remaining Limitations

1. **Tight Docker RAM (~3.70 GiB total):** Steady-state usage is already `~2.19 GiB` (`59.2%`). Concurrent OCR, Whisper transcription, or heavy LLM/RAG requests can cause high memory pressure or OOM kills. Recommend increasing Docker Desktop WSL2 memory to **6–8 GiB** before load testing.
2. **AI cold-start latency & `SentenceTransformer` fallback:** Eager import of `sentence_transformers`/`tensorflow` + Keras 3 incompatibility causes slow startup (>5 min under contention) and forces dense embeddings into fallback mode.
3. **`ai-service` container not recreated:** The new `start_period: 120s` in `docker-compose.yml` is validated via `docker compose config` but not yet applied to the running `aram-ai-service` instance (intentionally left running to preserve its healthy state and avoid a 5+ minute cold restart).
4. **No Docker-level `healthcheck` on `aram-core-backend` or `aram-frontend`:** Both are verified live via HTTP checks, though `docker ps` reports no health badge for them.
5. **Disk headroom on `C:` (`21.1 GB` free):** `aram-main-ai-service:latest` is `14.6 GB` and Docker build cache is `17.07 GB` (`1.78 GB` reclaimable). No pruning was performed per restrictions.
6. **Optional ML artifacts absent:** Six ONNX/pickle files logged as not found in `/app/models/`; `aram-ai-service` handles them gracefully via fallback paths.
7. **Full automated pytest/Maven test suites:** Not executed inside this health-verification pass to avoid heavy CPU/memory load on the 3.7 GiB host.

---

## 6. Production Deployment Blockers

Do **not** deploy to production until these are resolved:

1. **BLOCKED – `GEMINI_API_KEY` absent from `.env.production`:** Must be populated securely via environment/secret manager for live Gemini reasoning and OCR fallback (never via `VITE_*`).
2. **FAILED (in image) – Keras 3 / `tf-keras` incompatibility in `ai-service`:** Pin `tf-keras` (or decouple TensorFlow from `sentence-transformers` / lazy-load `EmbeddingService`) and rebuild on a host with adequate disk headroom.
3. **PARTIALLY VERIFIED – Production non-root MySQL initialization:** `docker-compose.prod.yml` correctly sets `MYSQL_USER`/`MYSQL_PASSWORD` for `aram_user` (which satisfies `ProductionSecurityGuard`), **but** this must be tested on a clean prod-like volume (dev MySQL only has `root`).
4. **BLOCKED (host sizing) – Image size & RAM budget:** Reduce `ai-service` image size (currently `14.6 GB` due to CUDA/TF/PyTorch wheels despite CPU-only runtime) and ensure production hosts provision sufficient RAM (≥ 6–8 GiB) and disk.
5. **Recommended before prod:**
   - Migrate from deprecated `google-generativeai` SDK and Python 3.10 when planning the next `ai-service` release.
   - Add an external HTTP probe / Compose healthcheck for `core-backend` (`/actuator/health`) and `frontend`.
   - Verify real end-to-end complaint submission, OCR upload, and chatbot flow against the running stack using authenticated test accounts.
