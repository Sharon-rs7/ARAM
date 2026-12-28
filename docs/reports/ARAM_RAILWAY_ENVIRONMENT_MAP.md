# ARAM – Complete Railway & Vercel Environment Variable Map

**Date:** `2026-12-28`  
**Security Rule:** Zero secret values are included in this document. Never place backend secrets in `VITE_*` variables.

---

## 1. Spring Boot Backend (`aram-backend`)

Source verified from: `application.properties`, `application-prod.properties`, `application-mysql.properties`, `ProductionSecurityGuard.java`, `DataInitializer.java`, `SmsService.java`, `WhatsAppService.java`.

| Variable Name | Required? | Secret? | Public/Private | Purpose / Notes | Manual Config? |
| :--- | :---: | :---: | :--- | :--- | :---: |
| `SPRING_PROFILES_ACTIVE` | **Required** | No | Private | Must be `mysql,prod` to activate MySQL + `ProductionSecurityGuard` | Yes |
| `PORT` | Auto/Optional | No | Private | Railway injects automatically; read via `server.port=${PORT:${SERVER_PORT:8082}}` (`application.properties:2`) | Auto |
| `APP_SEED_ENABLED` | **Required** | No | Private | Must be `false` (`ProductionSecurityGuard.java:61` aborts if `true`) | Yes |
| `DB_URL` | **Required** (recommended) | No | Private | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/aram_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata` (overrides default `createDatabaseIfNotExist=true`) | Yes |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | If `DB_URL` unset | No | Private | Fallback pieces for `application-prod.properties:11` (`DB_NAME=aram_db`) | Yes |
| `DB_USE_SSL` | Optional | No | Private | Default `true` in `application-prod.properties:11`; set `false` over private Railway network if MySQL lacks TLS | Yes |
| `DB_USERNAME` | **Required** | No | Private | **Must NOT be `root`** (`ProductionSecurityGuard.java:72`); use `aram_user` | Yes |
| `DB_PASSWORD` | **Required** | **Yes** | Private | Password for `aram_user` | Yes |
| `JWT_SECRET` | **Required** | **Yes** | Private | Unique random secret, `>= 32` chars (`ProductionSecurityGuard.java:81`) | Yes |
| `APP_ENCRYPTION_KEY` | **Required** | **Yes** | Private | Unique AES-GCM-256 key, `>= 16` chars (prefer 32+), non-default (`ProductionSecurityGuard.java:86`) | Yes |
| `INTERNAL_API_TOKEN` | **Required** | **Yes** | Private | Shared `>= 32`-char token sent to `aram-ai` and verified in `JobController.java:108`; **must match `aram-ai`** | Yes |
| `AI_INTERNAL_TOKEN` | Optional alias | **Yes** | Private | Fallback alias in `application-prod.properties:26`; set equal to `INTERNAL_API_TOKEN` | Yes |
| `AI_SERVICE_URL` | **Required** | No | Private | `http://aram-ai.railway.internal:8000` (must NOT contain `localhost`/`127.0.0.1`) | Yes |
| `AI_LOGS_MONGODB_ENABLED` | Optional | No | Private | Default `false` in `application-prod.properties:52`; set `true` when MongoDB is attached | Yes |
| `SPRING_DATA_MONGODB_URI` | Required if Mongo enabled | **Yes** | Private | Authenticated non-localhost URI ending in `/aram_ai_logs` (`ProductionSecurityGuard.java:101-106`) | Yes |
| `MONGO_URI` | Alias | **Yes** | Private | Fallback read by `application-prod.properties:53`; set equal to `SPRING_DATA_MONGODB_URI` | Yes |
| `SPRING_REDIS_ENABLED` | Optional (Rec: `true`) | No | Private | Default `false` in `application-prod.properties:51`; set `true` for WS pub/sub (`aram_notifications`), job queue (`aram_jobs_queue`), rate limit & WS tickets | Yes |
| `REDIS_HOST` | Required if Redis `true` | No | Private | Map `${{Redis.REDISHOST}}` (**not** `REDIS_URL`!) | Yes |
| `REDIS_PORT` | Required if Redis `true` | No | Private | Map `${{Redis.REDISPORT}}` | Yes |
| `REDIS_PASSWORD` | Required if Redis `true` | **Yes** | Private | Map `${{Redis.REDISPASSWORD}}` | Yes |
| `APP_FRONTEND_URL` | **Required** | No | Private | `https://aram-lyart.vercel.app` (used in email/SMS links) | Yes |
| `APP_CORS_ALLOWED_ORIGINS` | **Required** | No | Private | `https://aram-lyart.vercel.app` (comma-separated if multiple origins; used by `CorsConfig.java` & `WebSocketConfig.java`) | Yes |
| `APP_UPLOAD_DIR` | **Required** | No | Private | `/app/uploads` (attach Railway Volume at `/app/uploads`!) | Yes |
| `SUPERADMIN_EMAILS` | Recommended | No | Private | Comma-separated bootstrap Super Admin emails (`DataInitializer.java:46`) | Yes |
| `SUPERADMIN_PASSWORD` | Recommended | **Yes** | Private | Min 8 chars; `forcePasswordChange=true` on first login (`DataInitializer.java:155`) | Yes |
| `GOOGLE_CLIENT_ID` | Required for Google Login | No | Private | Must **exactly match** Vercel `VITE_GOOGLE_CLIENT_ID` | Yes |
| `APP_MAIL_ENABLED` | Optional | No | Private | `true` to enable SMTP notifications/invites | Yes |
| `SPRING_MAIL_USERNAME` | If mail `true` | **Yes** | Private | Gmail / SMTP username | Yes |
| `SPRING_MAIL_PASSWORD` | If mail `true` | **Yes** | Private | Gmail App Password / SMTP password *(rotate if previously shared in chat)* | Yes |
| `APP_SUPPORT_EMAIL` | Optional | No | Private | Support inbox address | Yes |
| `APP_SMS_PROVIDER` | Optional | No | Private | `MOCK` (fails closed returning `false` in `prod`), `TWILIO`, or `MSG91` | Yes |
| `TWILIO_ACCOUNT_SID` / `TWILIO_AUTH_TOKEN` / `TWILIO_PHONE_NUMBER` | If `TWILIO` | **Yes** | Private | Twilio live SMS credentials | Yes |
| `MSG91_AUTH_KEY` / `MSG91_SENDER_ID` / `MSG91_TEMPLATE_ID` | If `MSG91` | **Yes** | Private | MSG91 live SMS + DLT Flow template ID | Yes |
| `WHATSAPP_ENABLED` | Optional | No | Private | Default `false` in `application-prod.properties:58` (fails closed in `prod` if sandbox) | Yes |
| `WHATSAPP_PHONE_NUMBER_ID` / `WHATSAPP_ACCESS_TOKEN` | If WA `true` | **Yes** | Private | Meta WhatsApp Cloud API credentials | Yes |
| `APP_TTS_PROVIDER` / `GOOGLE_TTS_API_KEY` | Optional | **Yes** (key) | Private | Default `BROWSER_FALLBACK` (`application.properties:75`) | Optional |

---

## 2. FastAPI AI Service (`aram-ai`)

Source verified from: `ai-service/app/config.py`, `embedding_service.py`, `conversation_manager.py`, `case_memory.py`, `ocr_queue.py`, `llm/gemini_provider.py`, `llm/llm_router.py`, `rag/config.py`, `ai-service/Dockerfile`.

| Variable Name | Required? | Secret? | Public/Private | Purpose / Notes | Manual Config? |
| :--- | :---: | :---: | :--- | :--- | :---: |
| `PORT` | **Required** | No | Private | Set `8000` (`ai-service/Dockerfile:38` hardcodes `--port 8000`!) | Yes |
| `ENVIRONMENT` | **Required** | No | Private | Set `production` (triggers Mongo auth check in `config.py:42-45`) | Yes |
| `INTERNAL_API_TOKEN` | **Required** | **Yes** | Private | Unique `>= 32`-char secret; **must match `aram-backend`** (`config.py:39-41`) | Yes |
| `MONGO_URI` | **Required** | **Yes** | Private | Authenticated non-localhost URI (`@` required in `production` per `config.py:44`) | Yes |
| `MONGODB_DATABASE` | **Required** | No | Private | Set `aram_ai_logs` (`config.py:10`, matches `mongo-init.js:5`) | Yes |
| `GEMINI_API_KEY` | **Required** (for LLM/OCR) | **Yes** | Private | Server-side Google AI Studio key (`gemini_provider.py:28`, `ocr_engine.py:153`). Missing in `.env.production` today! | Yes |
| `GEMINI_MODEL` | **Required** (recommended) | No | Private | **Resolve mismatch:** `gemini_provider.py:29` defaults to `gemini-3.1-flash-lite`; `rag/config.py:38` defaults to `gemini-1.5-flash`. Set explicitly to a valid active model! | Yes |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Optional (Rec) | **Yes** (pass) | Private | Map Railway Redis vars; falls back to `in_memory` if unreachable | Yes |
| `BACKEND_URL` | Optional (worker) | No | Private | `http://aram-backend.railway.internal:8082` (for async worker callbacks) | Yes |
| `VECTOR_STORE_PATH` | Optional | No | Private | `/app/models/chatbot_retriever.pkl` (`rag/config.py:28`) | Yes |
| `USE_TF` / `TRANSFORMERS_NO_TF` / `USE_TORCH` | Built into Dockerfile | No | Private | Already set `0` / `1` / `1` in `ai-service/Dockerfile:6-8` | No |
| `EMBEDDINGS_PRELOAD` | Built into Dockerfile | No | Private | Default `false` (lazy load for fast startup) | No |
| `DEEPGRAM_API_KEY` / `STT_ENGINE` | Optional | **Yes** (key) | Private | Set `STT_ENGINE=whisper` if no Deepgram key | Optional |
| `WHISPER_MODEL_SIZE` / `WHISPER_DEVICE` / `WHISPER_COMPUTE_TYPE` | Optional | No | Private | Defaults: `base`, `cpu`, `int8` | Optional |
| `LLM_PROVIDER_PRIMARY` / `LLM_PROVIDER_FALLBACK` | Optional | No | Private | Defaults: `gemini` / `gemini` (`llm_router.py:13-14`) | Optional |
| `RAG_TOP_K` / `RAG_SIMILARITY_THRESHOLD` / `RAG_MAX_CONTEXT_CHUNKS` | Optional | No | Private | Defaults: `5`, `0.45`, `5` (`rag/config.py:14-22`) | Optional |

---

## 3. Railway Database Services

### MySQL 8.0 (`mysql`)
| Variable | Purpose | Secret? | Notes |
| :--- | :--- | :---: | :--- |
| `MYSQL_ROOT_PASSWORD` | Root admin password (auto-generated by Railway) | **Yes** | Do **not** pass to `aram-backend`! |
| `MYSQLDATABASE` | Default Railway DB | No | Create `aram_db` explicitly with `utf8mb4` |
| `MYSQLHOST` / `MYSQLPORT` | Private host & port (`3306`) | No | Reference via `${{MySQL.MYSQLHOST}}` / `${{MySQL.MYSQLPORT}}` |
| `aram_user` (created via SQL) | Least-privilege app user for `aram_db` | **Yes** (password) | Required because `ProductionSecurityGuard.java:72` blocks `root` |

### MongoDB 6+ (`mongodb`)
| Variable | Purpose | Secret? | Notes |
| :--- | :--- | :---: | :--- |
| `MONGOUSER` / `MONGOPASSWORD` | Authenticated root or app user (auto-generated by Railway) | **Yes** | Consider creating least-privilege `readWrite` user on `aram_ai_logs` (like `scripts/mongo-init.js`) |
| `MONGO_URL` (private) | Full authenticated URI | **Yes** | Ensure URI targets `/aram_ai_logs` (with `?authSource=admin` if root user) |

**Collections actually written in source code:**
- **FastAPI (`ai-service`):** `chatbot_logs`, `document_ocr_logs`, `document_verification_logs`, `case_assistant_logs`, `async_ocr_queue_logs`, `whisper_transcription_logs`, `ocr_verification_logs`
- **Spring Boot (`aram-backend`):** `contact_inquiries`, `ai_classification_logs`, `document_verification_logs`

### Redis 7 (`redis`)
| Variable | Purpose | Secret? | Notes |
| :--- | :--- | :---: | :--- |
| `REDISHOST` / `REDISPORT` / `REDISPASSWORD` | Connection parts for Spring Boot & FastAPI | **Yes** (password) | Both services read separate host/port/password vars, **not** `REDIS_URL` |

**Actual features depending on Redis:**
- Spring Boot: WebSocket notification pub/sub (`aram_notifications`), async job queue (`aram_jobs_queue`), distributed rate limiting (`RateLimitingFilter.java`), cross-replica WS tickets (`WebSocketTicketService.java`).
- FastAPI: persistent conversation state (`conversation_manager.py`), case memory (`case_memory.py`), OCR background queue (`ocr_queue.py`).
- **Mandatory or Optional?** **Optional for single-replica boot** (all components fall back to in-memory or catch/log errors), **strongly recommended** for live WebSocket notifications & persistent chat state.

---

## 4. Vercel Frontend (`aram-lyart.vercel.app`)

Source verified from: `src/services/api.js`, `src/context/NotificationContext.jsx`, `src/components/guide/CaseChatPanel.jsx`, `src/components/common/auth/GoogleAuthModal.jsx`, `src/components/common/Footer.jsx`, `src/components/common/landing/Contact.jsx`, `src/components/common/DemoHealthPanel.jsx`.

| Variable Name | Required? | Secret? | Public/Private | Exact Value Format |
| :--- | :---: | :---: | :--- | :--- |
| `VITE_API_BASE_URL` | **Required** | No | **Public** (baked in JS) | `https://<railway-backend-domain>/api` |
| `VITE_AUTH_SERVICE_BASE_URL` | **Required** | No | **Public** | `https://<railway-backend-domain>/api` |
| `VITE_WS_URL` | **Required** (for live WS) | No | **Public** | `wss://<railway-backend-domain>` (**no trailing slash, no `/ws`!**) |
| `VITE_USE_MOCKS` | **Required** | No | **Public** | `false` |
| `VITE_GOOGLE_CLIENT_ID` | Required for Google Login | No | **Public** | Same OAuth Client ID as backend `GOOGLE_CLIENT_ID` |
| `VITE_SUPPORT_EMAIL` | Optional | No | **Public** | e.g. `ouraramsupport@gmail.com` |
| `VITE_AI_SERVICE_BASE_URL` | Optional *(only `DemoHealthPanel.jsx:43`)* | No | **Public** | Leave unset if `aram-ai` stays private (all real AI calls go through `/api/ai/*` on `aram-backend`) |

> **Never add to Vercel:** `GEMINI_API_KEY`, `INTERNAL_API_TOKEN`, `JWT_SECRET`, `APP_ENCRYPTION_KEY`, `DB_PASSWORD`, `MONGO_URI`, `REDIS_PASSWORD`, `SPRING_MAIL_PASSWORD`, `TWILIO_AUTH_TOKEN`, `WHATSAPP_ACCESS_TOKEN`, `SUPERADMIN_PASSWORD`.
