# ARAM Legal Aid Platform — Feature Verification Matrix

Status legend:
- **Working and verified**: Verified via code + automated tests and/or live execution after final edit.
- **Partially working**: Core workflow works, with noted caveats or missing secondary subfeatures.
- **Broken**: Non-functional workflow.
- **Blocked — Awaiting User Approval**: Requires destructive data/schema/infra change.

| Feature / Workflow | Classification | Evidence Summary (Observed) |
| :--- | :--- | :--- |
| **Landing Page & `/about` Route** | **Working and verified** | Vite build succeeds (`npm run build`), `/about` implemented in [About.jsx](file:///e:/ARAM-main/src/pages/Legal/About.jsx), `Navbar.jsx` breakpoint shifted `md->lg` for tablet responsiveness, `PrivacyPolicy.jsx` raw `**` removed. |
| **Email/Password Auth & Registration** | **Working and verified** | Live `POST /api/auth/register` blocks privilege escalation (`400`), rejects duplicate emails (`400`); invalid login returns `401`; Maven `publicRegisterCannotCreateSuperAdmin` passes; `LoginForm` wires `rememberMe` and `DEV`-gates demo creds. |
| **Google SSO Login** | **Working and verified** *(Fail-closed without real Google ID Token)* | Backend `AuthService.loginWithGoogle()` verifies `idToken` via `oauth2.googleapis.com/tokeninfo` and refuses forged accounts (`unverifiedGoogleLoginMustFailClosed` passes in Maven `44/44`); frontend presets gated to `DEV`. *(Live real Google Sign-In UI requires configured Google OAuth Client ID).* |
| **Password Reset & OTP Security** | **Working and verified** | `/api/auth/reset-password-test` backdoor deleted & verified returning `404` (`resetPasswordTestBackdoorMustBeRemoved`); `SecureRandom`, constant-time verify, brute-force lockout, and rate limit `20`/min enforced; scratch OTP dumps removed. |
| **JWT Revocation & Logout-All** | **Working and verified** | Flyway `V16` `token_version` checked in `JwtFilter`, `AuthService.refresh()`, and WS handshake; incremented on `logout-all`, password change/reset, and status deactivation. |
| **Citizen Profile & Persistence** | **Working and verified** *(w/ UX caveat)* | District updates & profile persistence work via `/api/users/me`; `claimMobile` hijacking & `mobileVerified` spoofing removed. District dropdown remains required on Citizen save. |
| **Settings Center & Account Controls** | **Partially working** | All 7 frontend service calls (`changePassword` via `PUT /users/me/password`, `getDevices`, `enable2fa`, `disable2fa`, `logoutAllDevices`, `downloadDataReport`, `deleteAccountRequest`) now exist and mobile sticky bar is shifted to `bottom-16 lg:bottom-0`; backend 2FA/devices/deletion remain lightweight/stubbed vs full TOTP lifecycle. |
| **Citizen Grievance Submission & Triage** | **Working and verified** | Broken `POST /api/volunteers/recommend` HTTP 500 eliminated in [aiService.js](file:///e:/ARAM-main/src/services/aiService.js); AI classification/triage & `analyze.py` 3-arg fix verified in pytest (`79/79`). |
| **Public Case Tracking (`/track-complaint`)** | **Working and verified** | Added `complaintService.getComplaintDetails()` & updated `TrackComplaint.jsx` to support `ARAM-...` custom IDs and numeric IDs; compiled cleanly in `npm run build`. |
| **Citizen Dashboard & Complaint Details** | **Working and verified** | Citizen-to-citizen IDOR returns `403`; added `getActionPlan` and `getCostEstimate` in [complaintService.js](file:///e:/ARAM-main/src/services/complaintService.js). |
| **Evidence Upload, Download & OCR/Verify** | **Working and verified** | Static `/uploads/**` locked to `/uploads/profile/**`; `DocumentService` enforces participant/district access on upload/read/verify/ocr/result; FastAPI OCR/Verify requires `X-Internal-Token` & masks PII before MongoDB persistence. |
| **AI Legal Chatbot & Closed-Book RAG** | **Working and verified** *(BM25 index mode locally)* | `pytest tests/ -v` passes **79/79** (grounding safety, bilingual Tamil/Hindi/Tanglish routing, vague clarification, retrieval, API contracts, XSS tag stripping). Uses BM25 retrieval over 100-chunk index locally where `sentence-transformers` is omitted. |
| **Speech-to-Text (STT)** | **Partially working** *(Live Whisper/Deepgram keys unconfigured)* | Path traversal, extension allowlist, 25MB streaming cap, `verify_internal_token`, and `ffmpeg` subprocess timeouts fixed in [speech.py](file:///e:/ARAM-main/ai-service/app/routers/speech.py); `Chatbot.jsx` fixed to check `language?.startsWith("ta")`. External `DEEPGRAM_API_KEY` not provisioned here. |
| **Legal Guide Portal & CaseReview** | **Working and verified** | Removed fake hardcoded guide arrays and fixed `/admin/dashboard` -> `/guide/dashboard` navigation in [CaseReview.jsx](file:///e:/ARAM-main/src/pages/guide/CaseReview.jsx); helper notes & status endpoints enforce assignment checks. |
| **District / Regional Admin Portal** | **Working and verified** | Live IDOR check verified Chennai `ADMIN` sees only `5` Chennai users / `4` Chennai cases and receives `403` on non-Chennai user #1 and complaint #8 documents; added missing `getGuideRequests`, `approveGuideRequest`, `rejectGuideRequest`, and `getVolunteerAnalytics`. |
| **Super Admin Command Center** | **Working and verified** | Route `/superadmin/dashboard`, `ProtectedRoute.jsx`, `SecurityConfig`, `/api/admin/superadmin/**`, `/api/admin/ml-training/export/*`, and `exportCorrectionLogsCSV` locked strictly to `SUPER_ADMIN`. Deleted `/superadmin/audit/tamper`. |
| **Real-Time WebSockets & Notifications** | **Working and verified** | Enforced single-use 30s `?ticket=` via `POST /api/ws/ticket` (`WebSocketTicketService` + `WebSocketHandshakeInterceptor`, rejecting query JWTs & verified in Maven `48/48`); removed cross-tenant admin broadcast (`complaint == null`); district-scoped case escalations; synchronized session sends. |
| **Docker & Production Configs** | **Partially working** *(Static & Vite build verified; `docker` CLI missing on host)* | `docker-compose.yml`, `docker-compose.prod.yml`, `nginx.conf`, Dockerfiles, `.dockerignore`s, `ProductionSecurityGuard`, Mongo auth env, `mysql,prod` ordering, CI workflow, and `vite build` verified; live `docker compose up` & remote DB auth untested locally. |
| **Frontend Unit Test Suite (`vitest`)** | **Working and verified** | `npx vitest run` reports **23 passed, 0 failed (6/6 test files)** after fixing real `SubmitComplaint` `toastId` crash, `Input` required `*`, `AiResultCard` prop/corpus wording, and stale test mocks. |
| **Workspace PII Snapshot & Legacy `auth-service/` Dir** | **Blocked — Awaiting User Approval** | Gitignored `backups/` and detached `auth-service/` from Dockerfiles/compose; deleting [backups/aram_db_snapshot_20260916_111104.json](file:///e:/ARAM-main/backups/aram_db_snapshot_20260916_111104.json) & [auth-service/](file:///e:/ARAM-main/auth-service) awaits explicit user approval. |


---
**Hosting Readiness Update (`2026-12-22`):**
- **Google OAuth UI & Audience Check:** Renewed to load Google Identity Services (`VITE_GOOGLE_CLIENT_ID`) on frontend and fail closed in `prod` if `GOOGLE_CLIENT_ID` is unconfigured (`CommunicationIntegrationTest` passing; live Google Cloud Client ID unprovisioned locally).
- **Email, SMS & WhatsApp Pipelines:** Hardened HTML escaping/retry/footer links (`EmailService`), implemented real Twilio/MSG91 dispatch & OTP/mobile masking (`SmsService`), added Meta Cloud API timeouts & deduplicated `ComplaintService` alerts (`52/52` Maven tests; live external provider credentials unprovisioned locally).
- **Landing Branding:** Replaced political portrait with `/assets/aram_legal_hero.jpg` and updated independent initiative strings (`vite build` & `23/23` Vitest passing).
- **Women Privacy Complaints (`2026-12-22`):** **Working and verified** — Auto-sets `womenSensitive=true`, `preferredHelperGender=FEMALE`, and `identityVisibility=HIDDEN`; UI exposes explicit privacy dropdown (`SubmitComplaint.jsx`); `MapperService` masks `userName` to `"Protected Identity"`/`"Citizen (<District>)"` for guides/non-owners (`CommunicationIntegrationTest.mapperServiceMasksIdentityForHiddenWomenPrivacyComplaints`, **55/55 Maven**).
- **Pre-Inference AI Safety (`2026-12-22`):** **Working and verified** — Prompt-injection refusal (`SAFETY_REFUSAL`) and emergency escalation (`112`/`181`/`1930`/`1098`/`15100`) run before LLM calls (**81/81 Pytest**).


---

## Update: 23 December 2026 — Remediation Verification Evidence
- **Java Backend (`mvnw.cmd test`)**: 60 tests run, 0 failures, 0 errors, 0 skipped (includes 4 new tests in `ClaudeRemediationRegressionTest`).
- **Python AI & Safety (`pytest tests/test_claude_remediation.py -v`)**: 19 passed in 0.21s.
- **Frontend Regression (`npx vitest run src/__tests__/ClaudeRemediation.test.jsx`)**: 2 passed in 161ms.
- **Frontend Production Build (`npm run build`)**: Succeeded in 18.89s.
