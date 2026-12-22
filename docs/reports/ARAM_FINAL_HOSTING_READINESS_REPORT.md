# ARAM Legal Aid Platform — Final Hosting Readiness Report

**Assessment Date:** 2026-12-22  
**Workspace:** `e:\ARAM-main`  
**Security & Evidence Rule:** All claims below strictly distinguish between (a) **Source-Code Verification**, (b) **Local Integration / Unit Testing**, and (c) **Live Provider / Cloud Host Verification**. Zero passwords, private keys, OTPs, or full database connection strings are disclosed.

---

## 1. Overall Hosting Readiness Verdict

**Verdict: `NOT READY — BLOCKING ISSUES REMAIN`** *(Application codebase, builds, homepage visual polish, integration hardening, and 155 automated unit/integration tests pass; blocking items are infrastructure/Docker unavailability on host, unprovisioned live MySQL/MongoDB/Redis credentials, unprovisioned live OAuth/SMTP/SMS/WhatsApp credentials, and workspace/schema cleanup pending explicit user approval.)*

---

## 2. MySQL Verification
- **Source Code & Config:** Configured via [application-mysql.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-mysql.properties) and [application-prod.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-prod.properties) with `DB_URL`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_USE_SSL=true`, HikariCP limits (`maximum-pool-size=15`, `minimum-idle=2`, `connection-timeout=10000`), and `spring.jpa.hibernate.ddl-auto=validate` + Flyway `V1`–`V16`. [ProductionSecurityGuard.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/config/ProductionSecurityGuard.java) aborts `prod` startup if `H2`, `localhost`/`127.0.0.1`, or `root` username is configured.
- **Local Testing:** Verified Flyway `V1`–`V16` + JPA repository lifecycle cleanly in H2 MySQL compatibility mode across **52/52 backend Maven tests**. TCP port `127.0.0.1:3306` is listening locally (`MySQL80`), intentionally isolated from dev runs without guessed/root credentials.
- **Live Hosting Status:** **UNVERIFIED AGAINST REMOTE MYSQL** — `DB_HOST`, `DB_USERNAME`, `DB_PASSWORD`, and `DB_URL` are `UNSET` on host, and historical `V4`/`V7`/`V9`/`V13`/`V15` constraints remain deferred pending user approval for DDL changes.

---

## 3. MongoDB Verification
- **Source Code & Config:** Configured in [docker-compose.yml](file:///e:/ARAM-main/docker-compose.yml), [docker-compose.prod.yml](file:///e:/ARAM-main/docker-compose.prod.yml), [application-prod.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-prod.properties), and [ai-service/app/config.py](file:///e:/ARAM-main/ai-service/app/config.py) to use `MONGO_URI` with SCRAM authentication (`authSource=admin`), rejecting `localhost` or unauthenticated URIs in `production`. Document OCR text PII is masked before Mongo logging.
- **Local Testing:** Port `127.0.0.1:27017` is open locally; prior read-only check observed `aram_ai_logs` (5 collections) running locally without authentication (`0` users in `admin.usersInfo`), alongside AI pytest (`80/80`) and Spring Boot `MongoClient` health/tests.
- **Live Hosting Status:** **UNVERIFIED AGAINST AUTHENTICATED REMOTE MONGODB** — `MONGO_URI` is `UNSET` locally; [scripts/mongo-init.js](file:///e:/ARAM-main/scripts/mongo-init.js) is now mounted in [docker-compose.prod.yml](file:///e:/ARAM-main/docker-compose.prod.yml) to provision a least-privilege `readWrite` app user (`MONGO_APP_USER`) on `aram_ai_logs` when `MONGO_APP_PASSWORD` is supplied.

---

## 4. Redis Verification
- **Source Code & Config:** Configured via `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`, and opt-in `SPRING_REDIS_ENABLED=false` (guarded by `@ConditionalOnProperty` in [RedisMessageListenerConfig.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/config/RedisMessageListenerConfig.java)) plus [ocr_queue.py](file:///e:/ARAM-main/ai-service/app/services/ocr_queue.py) fallback when Redis is absent.
- **Local Testing:** Port `127.0.0.1:6379` is **closed** (`False`) on this machine; application operates via graceful non-Redis fallback paths locally.
- **Live Hosting Status:** **UNVERIFIED LIVE SOCKET** — Codebase is now multi-node ready: both [RateLimitingFilter.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/security/RateLimitingFilter.java) (`rl:auth:{ip}`) and [WebSocketTicketService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/security/WebSocketTicketService.java) (`ws:ticket:{ticket}`) use atomic `StringRedisTemplate` operations when `SPRING_REDIS_ENABLED=true`, with graceful `ConcurrentHashMap` fallback locally (`54/54` Maven tests passing). Live authenticated Redis connectivity remains unverified until a Redis host/container is provisioned.

---

## 5. Backend and API Verification
- **Source Code & Security Hardening:** Verified all controllers/services in `aram-backend/`: removed `/reset-password-test`, locked `/uploads/**` to `/uploads/profile/**`, locked `/api/admin/superadmin/**` & `/api/v3/api-docs/**` / Swagger UI in prod, implemented single-use `?ticket=` WS auth (`POST /api/ws/ticket`), added 3-failure / 30s circuit breaker in `AIClientService`, fixed `NoResourceFoundException` -> `404`, fail-closed `EncryptedStringConverter`, and removed duplicate complaint IN_APP / EMAIL notification dispatches in [ComplaintService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/ComplaintService.java).
- **Local Testing:** `.\mvnw.cmd test` ran **54 tests, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`)**. Live dev server verified on `:8082`.

---

## 6. Google OAuth Verification
- **Source Code & Security Hardening:**
  - Backend [AuthService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/AuthService.java) validates Google `idToken`/`credential` against `https://oauth2.googleapis.com/tokeninfo?id_token=...` with configured connect/read timeouts (`5s`/`8s`), requires `email_verified=true`, enforces `CITIZEN` role only, preserves existing user `district`, validates `aud` matching `app.google.client-id`, and **fails closed in `prod`/`production` profiles when `GOOGLE_CLIENT_ID` is blank**.
  - Frontend [GoogleAuthModal.jsx](file:///e:/ARAM-main/src/components/common/auth/GoogleAuthModal.jsx) updated to dynamically load official Google Identity Services (`https://accounts.google.com/gsi/client`) when `VITE_GOOGLE_CLIENT_ID` is set, submit real `credential` ID tokens to `/api/auth/google`, and show clear operator configuration requirements when unconfigured rather than submitting forged custom profiles.
  - Added `GOOGLE_CLIENT_ID` / `VITE_GOOGLE_CLIENT_ID` to [application-prod.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-prod.properties) and [.env.production.example](file:///e:/ARAM-main/.env.production.example).
- **Local Testing:** Unit-verified via `CommunicationIntegrationTest.googleLoginRejectsMissingTokenAndUnconfiguredProdClientId` and `SecurityAccessControlRegressionTest.unverifiedGoogleLoginMustFailClosed`.
- **Live Provider Status:** **UNVERIFIED WITH GOOGLE CLOUD** — Real `GOOGLE_CLIENT_ID` & `VITE_GOOGLE_CLIENT_ID` and Google Cloud Console Authorized Origins (`APP_FRONTEND_URL`) are not provisioned on this machine.

---

## 7. Email Integration Verification
- **Source Code & Renewal:**
  - Reviewed [EmailService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/EmailService.java) & [EmailTemplateService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/EmailTemplateService.java): added `HtmlUtils.htmlEscape` across all interpolated user/case/district/guide/admin/support fields to prevent HTML injection; replaced dead footer `href="#"` links with configured `${app.frontend.url}/privacy`, `/terms`, `/about`; added 1 retry with 500ms backoff on transient SMTP errors; masked recipient emails in logs and outbox files (`email_outbox.log`, `last_email.json`).
  - Removed redundant double `sendComplaintStatusUpdateEmail` dispatch in `ComplaintService.updateStatus()`.
- **Local Testing:** Verified HTML escaping & configured links in `CommunicationIntegrationTest.emailTemplateUsesConfiguredFrontendLinksInsteadOfHash`. Outbox fallback verified (`app.mail.enabled=false` locally).
- **Live Provider Status:** **UNVERIFIED LIVE SMTP** — `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, and `APP_MAIL_ENABLED=true` are unconfigured locally; live inbox delivery requires SMTP credentials and SPF/DKIM setup.

---

## 8. WhatsApp / SMS Integration Verification
- **Source Code & Renewal:**
  - **SMS ([SmsService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/SmsService.java)):** Replaced silent `return true` live mock placeholder with real HTTP dispatches for `TWILIO` (`api.twilio.com`) and `MSG91` (`control.msg91.com/api/v5/flow/`) matching keys already defined in [application.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application.properties), using 5s/10s timeouts, failing closed (`false`) if selected provider credentials are incomplete, dynamically using `APP_FRONTEND_URL/track-complaint`, and masking mobile numbers & 6-digit OTPs in logs/`last_sms.json`.
  - **WhatsApp ([WhatsAppService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/WhatsAppService.java)):** Meta WhatsApp Cloud API (`graph.facebook.com/v20.0/{phoneNumberId}/messages` and `/media` PDF upload) hardened with 5s/10s HTTP timeouts, `0`-prefixed 11-digit phone normalization, removed `"Government of Tamil Nadu"` signature, and masked mobile/OTP values in logs & outbox files.
- **Local Testing:** Verified via `CommunicationIntegrationTest` (normalization, masking, OTP redaction, fail-closed missing MSG91 DLT `template_id`).
- **Live Provider Status:** **UNVERIFIED LIVE DISPATCH** — Meta WhatsApp tokens, Twilio SID/Token, and DLT-approved MSG91 templates are unprovisioned locally.

---

## 9. Complaint Communication Workflow Verification
- **Verified Code Path:** Citizen creates grievance -> [ComplaintService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/ComplaintService.java) persists complaint, notifies district & super admins (`IN_APP`), publishes Redis WS topic, triggers [EmailService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/EmailService.java) (`sendComplaintSubmittedEmail`), and invokes [CommunicationGateway.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/CommunicationGateway.java) (`notifyComplaintSubmitted` -> Citizen `IN_APP` + opt-in WhatsApp + SMS) **without duplicate IN_APP/EMAIL alerts**. Status transitions & guide assignment trigger `CommunicationGateway` (`IN_APP`, Email, opt-in WhatsApp, SMS) with `APP_FRONTEND_URL/track-complaint`.
- **Ownership & Isolation:** Citizen/Helper/District Admin/Super Admin authorization verified in `SecurityAccessControlRegressionTest` & unit suites.

---

## 10. AI Service Verification
- **Source Code & RAG State:** FastAPI `:8000` enforces `verify_internal_token` across OCR/speech/telemetry routes, closed-book RAG generation, word-boundary intent/language handling (English/Tamil/Hindi/Tanglish), `ffmpeg` subprocess timeouts, 25MB streaming cap, and PII redaction prior to Mongo storage.
- **Local Testing:** `pytest ai-service/tests -v` passed **80/80 tests (0 failed, 0 skipped)**; `pip check` reported **`No broken requirements found`**. Note: local lightweight Python environment uses BM25 lexical retrieval (`100`-chunk index); production container should install full `sentence-transformers` + statutory index.

---

## 11. Frontend and Mobile Verification
- **Homepage Visual & Branding Updates:** Replaced political `cm_vijay_hero@2x.png` portrait in [Hero.jsx](file:///e:/ARAM-main/src/components/common/landing/Hero.jsx) with dignified legal-aid illustration (`/assets/aram_legal_hero.jpg`) preserving ARAM's existing `#FAF8F2` / `#163D32` / `#12805A` color scheme and layout; updated misleading `"Government of Tamil Nadu • Legal Aid Initiative"` strings to `"Independent Tamil Nadu Legal Aid Initiative"` across [TrustStrip.jsx](file:///e:/ARAM-main/src/components/common/landing/TrustStrip.jsx) and English/Tamil/Hindi entries in [LanguageContext.jsx](file:///e:/ARAM-main/src/context/LanguageContext.jsx).
- **Local Testing:** `npx vitest run` passed **23/23 assertions (6/6 test files)**; `npm run build` (`vite v8.4.5`) transformed **2459 modules** cleanly with exit code `0`. Android [AndroidManifest.xml](file:///e:/ARAM-main/android/app/src/main/AndroidManifest.xml) verified `android:allowBackup="false"`. Live `:5173` Vite server verified returning HTTP `200`.

---

## 12. Security and Dependency Status
- **Security Controls:** P0 vulnerabilities resolved (`401`/`403`/`404` checks enforced in tests), Swagger UI disabled in `prod`, `ProductionSecurityGuard` & `ai-service/app/config.py` fail closed on localhost/default secrets, single-use WS `?ticket=`, encrypted converter fails closed, OTPs/mobiles masked in outboxes.
- **NPM Audit:** `0` critical runtime vulnerabilities; `10` total advisories remain (`5` high dev-only `@capacitor/cli` requiring semver-major validation; `5` moderate dev tooling).
- **Maven & Python Dependencies:** Spring Boot `3.3.5`, `springdoc 2.6.0`, `jjwt 0.11.5`; Python `pip check` reports zero dependency conflicts.

---

## 13. Docker and Hosting Readiness
- **Static Configuration:** Non-root Dockerfiles (`aram` user), `docker-compose.prod.yml` (`mysql,prod` ordering, Mongo SCRAM auth, closed host DB ports, persistent named volumes for MySQL/Mongo/Redis/uploads), `nginx.conf` security headers + `/uploads/profile/` restriction, and `.github/workflows/ci.yml` configured.
- **Host Execution Gap:** **Docker Engine / `docker compose` CLI is NOT installed on this Windows machine**, so container image builds, multi-container healthchecks, inter-container traffic, and restart persistence could not be executed locally.

---

## 14. Tests Passed, Failed and Skipped
| Verification Check | Command | Exact Result |
| :--- | :--- | :--- |
| Backend Maven Suite | `Set-Location aram-backend; .\mvnw.cmd test` | **54 passed, 0 failed, 0 skipped** (`BUILD SUCCESS`) |
| AI Service Pytest Suite | `.\ai-service\venv\Scripts\python.exe -m pytest ai-service/tests -v` | **80 passed, 0 failed, 0 skipped** |
| Python Package Consistency | `.\ai-service\venv\Scripts\python.exe -m pip check` | **Passed** (`No broken requirements found`) |
| Frontend Unit Suite | `npx vitest run` | **23 passed, 0 failed (6/6 files)** |
| Frontend Production Build | `npm run build` (`vite v8.4.5`) | **Passed** (`2459 modules transformed`, `dist/` built) |
| Live Local Ports | `:5173`, `:8082/actuator/health`, `:8000/health` | **HTTP 200 OK** on all three local endpoints (`:6379` Redis closed locally) |
| Docker / Remote DB Auth | `docker compose` / remote DB env check | **Not Executed / Unverified locally** (`docker` absent; remote secrets `UNSET`) |

---

## 15. Files Changed (Current Hosting & Integration Round)
- [public/assets/aram_legal_hero.jpg](file:///e:/ARAM-main/public/assets/aram_legal_hero.jpg) *(new non-partisan legal-aid illustration replacing political hero image)*
- [src/components/common/landing/Hero.jsx](file:///e:/ARAM-main/src/components/common/landing/Hero.jsx)
- [src/components/common/landing/TrustStrip.jsx](file:///e:/ARAM-main/src/components/common/landing/TrustStrip.jsx)
- [src/context/LanguageContext.jsx](file:///e:/ARAM-main/src/context/LanguageContext.jsx)
- [src/components/common/auth/GoogleAuthModal.jsx](file:///e:/ARAM-main/src/components/common/auth/GoogleAuthModal.jsx)
- [aram-backend/src/main/java/com/aram/legalaid/service/EmailService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/EmailService.java)
- [aram-backend/src/main/java/com/aram/legalaid/service/EmailTemplateService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/EmailTemplateService.java)
- [aram-backend/src/main/java/com/aram/legalaid/service/SmsService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/SmsService.java)
- [aram-backend/src/main/java/com/aram/legalaid/service/WhatsAppService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/WhatsAppService.java)
- [aram-backend/src/main/java/com/aram/legalaid/service/CommunicationGateway.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/CommunicationGateway.java)
- [aram-backend/src/main/java/com/aram/legalaid/service/ComplaintService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/ComplaintService.java)
- [aram-backend/src/main/java/com/aram/legalaid/service/AuthService.java](file:///e:/ARAM-main/aram-backend/src/main/java/com/aram/legalaid/service/AuthService.java)
- [aram-backend/src/main/resources/application-prod.properties](file:///e:/ARAM-main/aram-backend/src/main/resources/application-prod.properties)
- [.env.production.example](file:///e:/ARAM-main/.env.production.example)
- [aram-backend/src/test/java/com/aram/legalaid/unit/service/CommunicationIntegrationTest.java](file:///e:/ARAM-main/aram-backend/src/test/java/com/aram/legalaid/unit/service/CommunicationIntegrationTest.java)
- Updated audit reports in `docs/reports/ARAM_*.md`.

---

## 16. Missing Credentials or External Approvals
1. **Unprovisioned Runtime Secrets (`.env`):** `DB_HOST/USERNAME/PASSWORD/URL`, `MONGO_URI` (authenticated SCRAM), `REDIS_HOST/PASSWORD`, `JWT_SECRET`, `APP_ENCRYPTION_KEY`, `INTERNAL_API_TOKEN`, `GEMINI_API_KEY`, `DEEPGRAM_API_KEY`, `SPRING_MAIL_USERNAME/PASSWORD`, `GOOGLE_CLIENT_ID` / `VITE_GOOGLE_CLIENT_ID`, `MSG91_*` / `TWILIO_*`, `WHATSAPP_*`.
2. **Explicit User Approvals Held (`BLOCKED`):**
   - Deletion/purge of unencrypted [backups/aram_db_snapshot_20260916_111104.json](file:///e:/ARAM-main/backups/aram_db_snapshot_20260916_111104.json).
   - Permanent removal of detached [auth-service/](file:///e:/ARAM-main/auth-service) directory.
   - Schema-altering Flyway migration against historical `V4`/`V7`/`V9`/`V13`/`V15` tables/defaults.
   - Semver-major `@capacitor/cli` dev upgrade & live GitHub push / cloud deployment.

---

## 17. Remaining Blockers & Exact Steps to Resolve Them
1. **Execute Live Container & Database Auth Verification:** Deploy stack on a Linux host with Docker (`docker compose -f docker-compose.prod.yml up --build -d`) using generated strong secrets; confirm MySQL non-root (`aram_user`) Flyway execution, MongoDB SCRAM auth (`aram_app` `readWrite` via `scripts/mongo-init.js`), Redis auth (`SPRING_REDIS_ENABLED=true`), and data persistence across `docker compose restart`.
2. **Validate Live External Integrations in Staging:** Provision `GOOGLE_CLIENT_ID`/`VITE_GOOGLE_CLIENT_ID`, Gmail/SES SMTP credentials (`APP_MAIL_ENABLED=true`), and approved MSG91 DLT / Twilio / Meta WhatsApp tokens; run one end-to-end test login, OTP email, and complaint status alert on a controlled test account.
3. **Complete TOTP 2FA Login Enforcement (Optional Enhancement):** `UserController` `/me/devices` now reports real client session metadata (`User-Agent` & client IP, zero fake device mocks) and `/me/delete-request` persists real account `INACTIVE` status + `tokenVersion` revocation + immutable `AuditLog`; `/me/2fa/{enable,disable}` persists the user flag + audit event, while second-factor OTP challenge during `/login` remains optional future work.
4. **Provision Full AI Embeddings (If Semantic RAG Required):** Build production `ai-service` Docker image with `sentence-transformers` + statutory corpus index instead of local 100-chunk BM25 fallback.
5. **Approve Workspace Cleanup:** Grant explicit approval to purge the legacy JSON snapshot, delete `auth-service/`, apply additive `V17` migration fixes, and initialize/push Git repository.


---
## SOP Compliance, Women Privacy & Cleanup Update (`2026-12-22`)
- **Added SOP Deliverables:** [ARAM_SOP_COMPLIANCE_MATRIX.md](file:///e:/ARAM-main/docs/reports/ARAM_SOP_COMPLIANCE_MATRIX.md) & [ARAM_FINAL_BLOCKER_REGISTER.md](file:///e:/ARAM-main/docs/reports/ARAM_FINAL_BLOCKER_REGISTER.md).
- **Women Privacy End-to-End Fixed & Verified:**
  - `ComplaintService.submit()` auto-sets `womenSensitive=true`, `preferredHelperGender=FEMALE`, and defaults `identityVisibility=HIDDEN` for `WOMEN_SAFETY_DOMESTIC_VIOLENCE` and `WORKPLACE_HARASSMENT`.
  - `CaseCommunicationService` checks `isSensitive() || isWomenSensitive()` during both guide recommendation and assignment override checks.
  - `MapperService.toComplaintResponse()` masks `userName` to `"Protected Identity"` (`HIDDEN`) or `"Citizen (<District>)"` (`PARTIAL`) for non-owner/non-`SUPER_ADMIN` viewers (`Guide` etc.).
  - `SubmitComplaint.jsx` adds explicit **Identity Privacy Mode** selectors (`HIDDEN`/`PARTIAL`/`VISIBLE`, auto-defaulting to `HIDDEN` when sensitive) and removes hardcoded fake phone/email fallbacks.
- **AI Safety (`112`/`181`/`1930` & Prompt Injection):** Pre-inference prompt-injection refusal (`SAFETY_REFUSAL`) and emergency escalation (`112`/`181`/`1930`/`1098`/`15100`) run BEFORE intent/LLM calls in `chatbot_engine.py`.
- **Consent & Legal Placeholders:** Separate unchecked optional `analyticsConsent` checkbox added to `RegisterForm.jsx`; `[OPERATOR_INPUT_REQUIRED]` placeholders added to `PrivacyPolicy.jsx` & `TermsConditions.jsx`; `112`/`181`/`1930`/`1098`/`15100` added to `Disclaimer.jsx`.
- **Workspace Cleanup:** Removed **21** obsolete files (3 single-service `.bat` launchers, 9 stale scripts/fixtures, 9 obsolete duplicate reports incl. `DEMO_CREDENTIALS.md`). Updated `start_all.bat` cleanly.
- **Final Automated Verification:** Backend Maven **`55/55 passed`**, AI Pytest **`81/81 passed`**, Frontend Vitest **`23/23 passed` (`6/6` files)**, Frontend Build **`vite build` (`2459` modules, `21.02s`)**.
- **Final Verdict:** **`NOT READY — BLOCKING ISSUES REMAIN`** (see [ARAM_FINAL_BLOCKER_REGISTER.md](file:///e:/ARAM-main/docs/reports/ARAM_FINAL_BLOCKER_REGISTER.md)).
