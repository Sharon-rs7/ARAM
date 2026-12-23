# ARAM Legal Aid Platform — API, Architecture & Database Integrity Audit

## 1. Microservice Architecture Verification
| Component | Runtime Responsibility | Communication Path | Findings & Fixes Applied |
| :--- | :--- | :--- | :--- |
| **Frontend (`src/`)** | React 19 + Vite SPA; role dashboards (`CITIZEN`, `GUIDE`, `ADMIN`, `SUPER_ADMIN`). | REST `/api/**` + WebSocket `/ws/**` to Spring Boot (`:8082`). | Fixed 14 nonexistent service method calls (`userService`, `complaintService`, `regionalAdminService`, `volunteerService`), eliminated `POST /api/volunteers/recommend` 500s, aligned `api.js` 401/logout cleanup. |
| **Core Backend (`aram-backend/`)** | Primary monolith API (`:8082`) handling Auth/JWT, RBAC, Complaints, Documents, Helper workflows, Admin governance, PDF/CSV exports, WebSockets, and AI HTTP orchestration. | JPA/MySQL (or H2 `dev`), Flyway (`V1`–`V16`), WebClient/RestTemplate -> AI service (`:8000`) with `X-Internal-Token`. | Hardened `SecurityConfig`, `JwtFilter`, `AdminController`, `DocumentService`, `VolunteerPerformanceController`, `GlobalExceptionHandler`. Added `V16__add_token_version_to_users.sql`. |
| **AI Service (`ai-service/`)** | FastAPI microservice (`:8000`) running NLP language detection, intent routing, BM25/hybrid RAG retrieval, closed-book LLM synthesis/fallback, OCR/PII masking, STT (`Deepgram`/`Whisper`). | Authenticated internal HTTP (`X-Internal-Token`) + MongoDB (`aram_ai_logs`) + Redis/in-memory state. | Enforced `verify_internal_token` across OCR/telemetry/speech routes; fixed `analyze.py` 4-arg crash, `legal_gate` & `reranker` BM25 domain matching, closed-book grounding, and PII masking. |
| **Legacy Auth Service (`auth-service/`)** | Obsolete partial duplicate of auth/user CRUD (`:8081`). Uncompilable (`PasswordResetService.java`). | Shared `aram_db` schema (`ddl-auto=update`). | **Detached from `docker-compose*.yml`** and removed `.permitAll()` from `/api/admin/users-internal/**`. Directory deletion awaits approval. |

---

## 2. Database & Migration Integrity Audit
- **MySQL 8.0 (`MySQL80` running on `:3306`) & H2 `dev`/`test`:**
  - Flyway migrations `V1` through `V15` plus newly added [V16__add_token_version_to_users.sql](file:///e:/ARAM-main/aram-backend/src/main/resources/db/migration/V16__add_token_version_to_users.sql) (`ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;`) execute cleanly in automated H2 integration tests (`48/48` pass).
  - [ProductionSecurityGuard.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/config/ProductionSecurityGuard.java) and [application-prod.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-prod.properties) + [application-mysql.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-mysql.properties) enforce MySQL (`H2` rejected), non-`localhost` URLs, non-`root` DB username, SSL default, HikariCP pool limits, and non-default secrets. Remote MySQL authentication could not be tested on this machine (`DB_*` env vars `UNSET`).
  - **Deferred Schema Remediation (Awaiting User Approval):** `V4` unique constraint blocking re-analysis/re-OCR, `V7` complaint sequence race, `V9` unique constraint blocking invitation resend, and `V13` (`mobile_verified=TRUE` / `whatsapp_opt_in=TRUE` column defaults) require explicit approval before running altering DDL migrations against existing databases.
- **MongoDB (`localhost:27017` locally, SCRAM auth configured in Compose):**
  - Observed live local collections (`aram_ai_logs`: `ai_classification_logs`, `chatbot_logs`, `async_ocr_queue_logs`, `case_ai_context`, `document_verification_logs`), with `admin.usersInfo` count = `0` (local dev instance has authentication disabled).
  - Updated [docker-compose.yml](file:///e:/ARAM-main/docker-compose.yml), [docker-compose.prod.yml](file:///e:/ARAM-main/docker-compose.prod.yml), and [ai-service/app/config.py](file:///e:/ARAM-main/ai-service/app/config.py) to enforce `authSource=admin` SCRAM credentials and fail closed in `production` on unauthenticated `localhost` URIs.
  - Fixed PII leak where `/documents/ocr` & `/documents/verify` stored unmasked `exactText`/`rawText` into MongoDB; stripped raw text keys prior to logging and applied expanded regex redaction.
- **Data At-Rest Protection:**
  - [EncryptedStringConverter.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/util/EncryptedStringConverter.java) fixed to fail closed (`IllegalStateException`) rather than silently downgrading to plaintext.

---

## 3. REST API Contract Fixes Verified
1. `PUT /api/users/me/password`, `GET /api/users/me/devices`, `POST /api/users/me/2fa/{enable,disable}`, `POST /api/users/me/logout-all`, `GET /api/users/me/data-report`, `POST /api/users/me/delete-request`: Wired cleanly in [userService.js](file:///e:/ARAM-main/src/services/userService.js).
2. `GET /api/citizen/complaints/{id}`, `action-plan`, `cost-estimate`: Wired in [complaintService.js](file:///e:/ARAM-main/src/services/complaintService.js) + custom ID `ARAM-...` support in [TrackComplaint.jsx](file:///e:/ARAM-main/src/pages/Citizen/TrackComplaint.jsx).
3. `GET /api/admin/helpers`, `PUT /api/admin/helpers/{id}/{verify,reject}`: Wired in [regionalAdminService.js](file:///e:/ARAM-main/src/services/regionalAdminService.js).
4. `GET /api/admin/volunteers/{id}/analytics`: Wired in [volunteerService.js](file:///e:/ARAM-main/src/services/volunteerService.js) (`getVolunteerAnalytics`).
5. `POST /api/auth/reset-password-test` & `POST /api/admin/superadmin/audit/tamper`: Removed permanently.
6. `POST /api/volunteers/recommend` (dead client call causing HTTP 500): Eliminated in [aiService.js](file:///e:/ARAM-main/src/services/aiService.js).
7. AI `POST /recommend/documents` (`analyze.py:306`): Fixed `TypeError` calling `recommend_documents` with 4 args instead of 3.


---
**Update (`2026-12-22`):**
- Verified Redis socket `127.0.0.1:6379` closed locally (`spring.redis.enabled=false`); `RateLimitingFilter` and `WebSocketTicketService` remain single-node in-memory until Redis-backed stores are added for multi-instance deployment.
- Renewed integration contracts across `EmailService` (HTML escaping, retry, valid footer URLs), `SmsService` (Twilio/MSG91 REST dispatch, OTP masking), `WhatsAppService` (HTTP timeouts, `0`-prefix normalization), `AuthService` (Google OAuth prod `GOOGLE_CLIENT_ID` guard), and `ComplaintService` (deduplicated notifications). Automated suite re-verified at **52/52** Maven tests (`CommunicationIntegrationTest` + existing).
- **SOP Update (`2026-12-22`):** Verified `HelperController` returns live database counts instead of hardcoded integers, `MapperService` masks identity for `HIDDEN`/`PARTIAL` cases, and `FileUploadValidator` magic-byte checks pass **15/15**. ClamAV malware scanning remains a hosting ops blocker (`BLK-06`).


---

## Update: 23 December 2026 — Committed H2 Database Inspection
- **Inspected `aram-backend/data/aram_db.mv.db` (Read-Only via H2 Shell):** Verified 155 rows in `USERS` (`admin@aram.ai`, `advocate@aram.ai`, `officer@aram.ai`, `citizen@aram.ai`, `volunteer@aram.ai`, `volunteer1..150@aram.ai`) and 8 rows in `COMPLAINTS`. No real citizen PII found. File preserved pending user approval to untrack/delete.
