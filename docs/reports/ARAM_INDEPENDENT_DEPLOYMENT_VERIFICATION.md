# ARAM — Independent Deployment & Production Readiness Verification

**Verification Timestamp:** `2026-12-22`  
**Security Rule Compliance:** Zero passwords, tokens, encryption keys, or complete connection strings are printed in this report. Only credential source, masked presence (`SET`/`UNSET`), permission assessment, and verified test outcomes are recorded.

---

## Architecture Diagram (Discovered & Configured Deployment Topology)

```mermaid
flowchart LR
  User["Citizen / Guide / Admin Browser or Capacitor App"] -->|HTTPS / WSS| Proxy["Frontend Hosting: Nginx Container (nginx.conf) or Vercel (vercel.json)"]
  Proxy -->|"/api/** & /ws/updates"| Backend["Spring Boot Core Backend (:8082, aram-backend/Dockerfile)"]
  Proxy -->|"/ai-api/** or Direct VITE_AI_SERVICE_BASE_URL"| AI["FastAPI AI Service (:8000, ai-service/Dockerfile)"]
  Backend -->|"HTTP + X-Internal-Token (Circuit Breaker)"| AI
  Backend -->|"JDBC / MySQL 8.0 + Flyway V1-V16"| MySQL[("MySQL 8.0 (aram_db, non-root aram_user)")]
  Backend -.->|"Optional Log Sync (AI_LOGS_MONGODB_ENABLED)"| Mongo[("MongoDB 6.0 (aram_ai_logs, SCRAM Auth)")]
  AI -->|"PyMongo SCRAM Auth"| Mongo
  Backend -.->|"Optional Rate/Session Store (SPRING_REDIS_ENABLED)"| Redis[("Redis 7 (Password Auth)")]
  AI -.->|"Async OCR Queue / In-Memory Fallback"| Redis
  Backend -->|"APP_UPLOAD_DIR Persistent Volume"| Storage[("/app/uploads (Profile Avatars + Evidence)")]
```

---

## A. Deployment Independence

- **Does ARAM currently run independently of the developer's local system on this machine?** **Partially in code/configuration; NOT yet proven live in an independent runtime.**
- **What is genuinely remote / containerized in repo configuration:**
  - Frontend SPA builds statically (`vite build` -> `dist/`) for either Nginx ([nginx.conf](file:///e:/ARAM-main/nginx.conf), [Dockerfile](file:///e:/ARAM-main/Dockerfile)) or Vercel ([vercel.json](file:///e:/ARAM-main/vercel.json)) with build-time `VITE_*` variables.
  - Spring Boot (`aram-backend`) and FastAPI (`ai-service`) both have container images defined (`aram-backend/Dockerfile`, `ai-service/Dockerfile`, non-root users, healthchecks) and Compose orchestration ([docker-compose.yml](file:///e:/ARAM-main/docker-compose.yml), [docker-compose.prod.yml](file:///e:/ARAM-main/docker-compose.prod.yml)) using container service hostnames (`mysql`, `mongodb`, `redis`, `ai-service`, `core-backend`) and Docker named volumes (`aram_mysql_data`, `aram_mongo_data`, `aram_redis_data`, `aram_uploads`).
  - Fail-closed startup guards ([ProductionSecurityGuard.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/config/ProductionSecurityGuard.java) & [ai-service/app/config.py](file:///e:/ARAM-main/ai-service/app/config.py)) now **abort production startup** if H2, `localhost`/`127.0.0.1` DB/AI URLs, `root` MySQL username, Swagger UI, default dev tokens (`test-internal-token-32-chars-long-secure!`), or default AES keys (`ARAMLegalAidEncryptionSecretKey2026`) are detected.
- **Which local dependencies / host gaps remain on this machine:**
  - **No Docker Engine installed on host:** `docker` / `docker compose` CLI is absent on this Windows system, so containerized builds/boots could not be executed locally.
  - **No remote DB or secret env vars provisioned:** Zero `.env` files exist and all checked OS environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_URL`, `MONGO_URI`, `SPRING_DATA_MONGODB_URI`, `REDIS_HOST`, `REDIS_PASSWORD`, `JWT_SECRET`, `APP_ENCRYPTION_KEY`, `INTERNAL_API_TOKEN`, `GEMINI_API_KEY`, `DEEPGRAM_API_KEY`, `SPRING_PROFILES_ACTIVE`) are `UNSET`.
  - **Host DB instances observed:** Local `MySQL80` (`127.0.0.1:3306`) and unauthenticated local `MongoDB` (`localhost:27017`, `0` users in `admin.usersInfo`, co-located with non-ARAM developer DBs `college`, `kce`, `mediccare`) are developer-laptop services, NOT production databases. Local Spring Boot daemon runs on default `dev` H2 profile for local testing only.
  - **Deleted local debt:** Removed 13 empty 0-byte frontend files, replaced hardcoded `E:\OurAram\My-aram-app` paths in `start_*.bat`, and fixed `application-prod.properties`, `application-mysql.properties`, `generate_env.py`, `.env*.example`, and `ocr_queue.py`.

---

## B. Database Verification

| Check | MySQL | MongoDB |
| :--- | :--- | :--- |
| **Credential configured** | `UNSET` on host (`DB_HOST`, `DB_USERNAME`, `DB_PASSWORD`, `DB_URL` unset; `.env` absent). `application-prod.properties` & `application-mysql.properties` now require env vars with no default password. | `UNSET` on host (`MONGO_URI`, `SPRING_DATA_MONGODB_URI` unset). `docker-compose*.yml` updated to require `MONGO_USERNAME` / `MONGO_PASSWORD` (`authSource=admin`). |
| **Authentication tested** | **Not testable for remote/prod** (no provisioned MySQL app credentials on host; local `MySQL80` socket reachable on `:3306`, not accessed with guessed/root creds). | **Local unauthenticated instance only:** `localhost:27017` accepted connections with `usersInfo` count = `0` (auth disabled locally). Authenticated production SCRAM auth could not be tested without a remote/containerized auth server. |
| **Remote/independent host** | **No** — local Windows service `MySQL80` only on this machine; Compose configures isolated `mysql` container (`aram-internal-network`). | **No** — local Windows `MongoDB` service only on this machine; Compose configures isolated `mongodb` container (`aram-internal-network`). |
| **TLS status** | Enforced default `DB_USE_SSL=true` in [application-prod.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-prod.properties) & [application-mysql.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-mysql.properties); overridden cleanly only if internal container network sets `DB_USE_SSL=false`. | Configurable via `mongodb+srv://...` TLS in managed Atlas/cloud `.env`; local host instance has no TLS. |
| **Permissions checked** | Guarded at code level: [ProductionSecurityGuard.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/config/ProductionSecurityGuard.java) rejects `root` DB username in `prod`. Compose configures `aram_user`. | Guarded in Compose + [ai-service/app/config.py](file:///e:/ARAM-main/ai-service/app/config.py) (rejects missing `@` credentials in `prod`). Note: Compose currently uses `MONGO_INITDB_ROOT_*` unless an init script creates a scoped app user in `aram_ai_logs`. |
| **Application connection** | H2 (`dev`/`test`) + Flyway `V1`–`V16` verified (`48/48` Maven tests); live MySQL connection unverified until `.env` DB creds are provisioned. | Verified live reads on local `aram_ai_logs` (5 collections, e.g., `ai_classification_logs`: 401, `chatbot_logs`: 35) from AI service & test suite (`80/80`). |
| **Read/write test** | Verified via Flyway `V1`–`V16` + JPA CRUD in Maven integration tests (`48/48` on H2 `MODE=MySQL`); avoided mutating any local MySQL data. | Observed live collection state read-only (`aram_ai_logs`); avoided writing to or deleting local developer DB records. |
| **Production readiness** | **BLOCKED on credential & host provisioning** (config/guards hardened; remote DB connection unverified locally). | **BLOCKED on authenticated host provisioning** (local MongoDB unauthenticated; Compose SCRAM config untested without Docker). |

---

## C. Test Evidence

| Verification Area | Command / Mechanism | Result |
| :--- | :--- | :--- |
| **Backend (`aram-backend`)** | `cd aram-backend && .\mvnw.cmd test` | **48 passed, 0 failed, 0 skipped** (includes `ProductionSecurityGuardTest` 2/2, `SecurityAccessControlRegressionTest` covering `/v3/api-docs` & `/swagger-ui/index.html` -> `401`, single-use `POST /api/ws/ticket`). |
| **AI Service (`ai-service`)** | `cd ai-service && .\venv\Scripts\python.exe -m pytest tests/ -v` | **80 passed, 0 failed, 0 skipped** (includes `test_production_security_guard_rejects_localhost_mongo_and_default_token`, RAG BM25 retrieval/grounding, multilingual, API auth). |
| **Frontend Build** | `npm run build` (`vite v8.4.5`) | **PASSED** (`dist/` compiled cleanly, `2459` modules). |
| **Frontend Unit Tests** | `npx vitest run` | **23 passed, 0 failed (6/6 test files)** (`AiResultCard.test.jsx`, `common.test.jsx`, `complaintService.test.js`, `SubmitComplaint.test.jsx` + existing passing suites; fixed real `toastId` `ReferenceError` in `SubmitComplaint.jsx`, added required `*` to `Input.jsx`, added `result` fallback + removed hardcoded `1,306` in `AiResultCard.jsx`). |
| **Dependency Audit (`npm`)** | `npm audit fix` + `npm audit` | Reduced vulnerabilities from **25 (`3 critical, 16 high, 6 moderate`)** → **10 (`0 critical, 5 high [dev-only @capacitor/cli major bump], 5 moderate [glob, minimatch, @vitest/mocker]`)**. Zero runtime criticals remain. |
| **Docker Build / Compose Validation** | `docker version` / `docker compose` check | **NOT RUN ON HOST** — `docker` CLI is not installed on this Windows machine. Static inspection verified `mysql,prod` ordering, auth env vars, non-root users, and Vite build `ARG`s. |
| **DB Authentication & Persistence Tests** | Host service & env inspection + Python `pymongo` / socket check | Host OS env vars all `UNSET`; local `MySQL80` (`:3306`) & local unauthenticated `MongoDB` (`:27017`) observed; **remote/container DB auth & restart persistence remain unverified until deployed on target host/Docker**. |
| **End-to-End & Security Regression** | Maven + Pytest + Vitest + live HTTP checks on `:8082`/`:8000` | Backend & AI security/IDOR/RBAC verified live & in automated suites; new WS ticket + Swagger lockout verified in MockMvc (`48/48`) and re-checked on restarted live `:8082`. |

---

## D. Remaining Issues

| Issue | Severity | Root Cause | Affected Files | Impact | Required Action | Approval Needed? |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **No remote/containerized MySQL & MongoDB authentication test run** | Critical | Docker Engine missing locally; `.env` & OS DB credentials `UNSET` on host. | Deployment environment, [docker-compose.prod.yml](file:///e:/ARAM-main/docker-compose.prod.yml) | Cannot empirically prove non-laptop DB auth, container-to-container networking, or volume persistence from this machine. | Run `docker compose -f docker-compose.prod.yml up --build` on target Linux/Docker server with provisioned `.env` secrets and verify MySQL, MongoDB SCRAM auth, and volume survival after `docker compose restart`. | Yes (infra/deployment) |
| **Unencrypted PII snapshot on disk** | Critical | Historical DB export stored in workspace. | [backups/aram_db_snapshot_20260916_111104.json](file:///e:/ARAM-main/backups/aram_db_snapshot_20260916_111104.json) | 75 user emails/mobiles and 24 complaints sit unencrypted in workspace. | Securely scrub or delete snapshot file (already gitignored). | **Yes** |
| **Legacy `auth-service/` directory on disk** | High | Obsolete duplicate microservice (`PasswordResetService.java` does not compile). | [auth-service/](file:///e:/ARAM-main/auth-service) | Dead code maintenance burden (already removed from Compose and `.permitAll()`). | Permanently delete `auth-service/` directory. | **Yes** |
| **Historical Flyway `V4`/`V7`/`V9`/`V13`/`V15` DDL constraints** | High | Pre-existing unique constraints, sequence race, and `TRUE` column defaults. | `aram-backend/.../db/migration/V4..V15` | Can block re-OCR/re-analysis or set opt-in defaults wrongly on existing DBs. | Write & apply additive corrective Flyway migration `V17`. | **Yes** |
| **Scoped least-privilege MongoDB app user vs root init user** | Medium | Docker Mongo image creates root user from `MONGO_INITDB_ROOT_*`. | [docker-compose.prod.yml](file:///e:/ARAM-main/docker-compose.prod.yml) | App uses container-level root Mongo account unless a DB init JS creates a `readWrite`-only user on `aram_ai_logs`. | Add `mongo-init.js` creating least-privilege `aram_ai_logs` user. | No (safe improvement) |
| **Stubbed 2FA / Active Device / Delete endpoints** | Medium | [UserController.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/controller/UserController.java) toggles booleans & returns simulated devices/review message. | `UserController.java`, `SettingsCenter.jsx` | Real TOTP QR verification, per-device refresh-token revocation list, and automated anonymization are incomplete. | Implement stateful TOTP + session table + anonymization job before launch. | No (feature work) |
| **Full dense embeddings & statutory corpus (`sentence-transformers`)** | Medium | Minimal local venv lacks `sentence-transformers`; 100-chunk template corpus active locally. | `ai-service/models/chatbot_retriever.pkl`, `requirements.txt` | BM25 lexical retrieval passes tests (`80/80`), but lacks neural multilingual embeddings & full statutory sections. | Install full `requirements.txt` on build server and run `build_index.py` on statutory docs. | No |
| **5 high `@capacitor/cli` dev advisories + 5 moderate dev advisories** | Low/Med | `@capacitor/cli` fix requires semver-major change (`0.0.113`). | `package.json`, `package-lock.json` | Dev/CLI tooling only (zero critical runtime deps remain vulnerable). | Validate Capacitor CLI upgrade in dedicated mobile build test. | **Yes** (breaking change check) |

---

## E. Final Verdict

**Verdict: `NOT READY`** *(specifically for independent production deployment)*

- **Reasoning:** Code, build, security controls, and automated tests (`48/48` backend, `80/80` AI, `23/23` frontend unit tests, `vite build`, zero runtime critical npm advisories, single-use WS tickets, fail-closed `ProductionSecurityGuard`, AI circuit breaker, CI workflow) are **verified clean at code/staging level**. However, under this mission's strict proof standard, **independent deployment cannot be declared `STAGING READY` or `PRODUCTION READY` yet** because neither Docker Engine nor provisioned remote/containerized MySQL and authenticated MongoDB instances exist on this host to execute live container startup, authenticated DB reads/writes, inter-container traffic, and volume persistence across restarts.
