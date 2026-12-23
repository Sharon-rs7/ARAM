# ARAM Legal Aid Platform — Missing Features & Technical Debt Inventory

## 1. Missing / Stubbed Enterprise Capabilities Identified
1. **Account Security Controls (`UserController.java`):** `GET /api/users/me/devices` now inspects live session `User-Agent` & client IP with `tokenVersion` (zero simulated IPs); `POST /api/users/me/delete-request` now deactivates the account (`UserStatus.INACTIVE`), revokes active tokens (`tokenVersion + 1`), and writes an immutable `AuditLog`; `/me/2fa/{enable,disable}` persists the user flag and audit event, while second-factor OTP challenge during `/login` remains optional future TOTP work.
2. **Dense Multilingual Neural Embeddings (`sentence-transformers`) in Local/Minimal Builds:** Heavy ML packages (`sentence-transformers`, `tensorflow`, `easyocr`, `faster-whisper`) are listed in `requirements.txt` and `chatbot_retriever.pkl` fallback builds produce BM25-backed retrieval. Provisioning GPU/CPU `sentence-transformers` + full statutory corpus (beyond the 100-chunk template index) with real `section` metadata is needed for semantic similarity retrieval at scale.
3. **Persistence-Verified Outbox & Async AI Pattern:** `AIClientService` now includes connect/read timeouts and a 3-failure / 30s thread-safe circuit breaker (`executeWithCircuitBreaker`), while `@Transactional` in `ComplaintService` still spans synchronous AI triage calls.
4. **Automated Encrypted Backups & Restore Drills:** CI build/test workflow is now implemented at [.github/workflows/ci.yml](file:///e:/ARAM-main/.github/workflows/ci.yml), while automated encrypted MySQL/MongoDB snapshots and restore tests remain to be provisioned in target ops infrastructure.
5. **Redis Multi-Replica WebSocket & Rate-Limiter Stores (`Implemented`):** `WebSocketTicketService` (`ws:ticket:{ticket}` with 30s TTL) and `RateLimitingFilter` (`rl:auth:{ip}`) now support atomic `StringRedisTemplate` storage when `SPRING_REDIS_ENABLED=true`, falling back cleanly to local `ConcurrentHashMap` in dev/single-node deployments.
6. **WCAG 2.1 AA & Full Trilingual UI Parity:** Core UI components (`Input` required `*`, mobile `Chatbot`/`SettingsCenter`/`Navbar`/`Topbar`) were hardened, while secondary dashboards still retain hardcoded English strings, missing `aria-live` regions, modal focus traps, and low-contrast muted greens.
7. **Mobile & Dev Tooling Polish:** Set `android:allowBackup="false"` in `AndroidManifest.xml`, deleted 13 empty 0-byte files, patched Vitest (`23/23` pass), and ran `npm audit fix` (`0` criticals; `5` dev-only `@capacitor/cli` highs require semver-major validation).
8. **DPDP Act 2023 Legal Alignment & Telemetry Cleanup:** Landing hero/trust messaging and explicit statutory disclaimer consent toggles (rather than pre-checked defaults) should be reviewed by legal/product owners before public citizen launch.

9. **Live Hosting Secrets & Redis Multi-Node Backing (`2026-12-22`):** While `RateLimitingFilter` and `WebSocketTicketService` work reliably on single instances, distributed Redis backing should be added before horizontal multi-replica scaling, alongside operator provisioning of `.env` credentials (`DB_*`, `MONGO_URI`, `REDIS_*`, `GOOGLE_CLIENT_ID`, SMTP, MSG91/Twilio, Meta WhatsApp). See [ARAM_FINAL_HOSTING_READINESS_REPORT.md](file:///e:/ARAM-main/docs/reports/ARAM_FINAL_HOSTING_READINESS_REPORT.md).

- **SOP Update (`2026-12-22`):** See [ARAM_SOP_COMPLIANCE_MATRIX.md](file:///e:/ARAM-main/docs/reports/ARAM_SOP_COMPLIANCE_MATRIX.md) & [ARAM_FINAL_BLOCKER_REGISTER.md](file:///e:/ARAM-main/docs/reports/ARAM_FINAL_BLOCKER_REGISTER.md). Remaining open items: ClamAV malware sidecar (`BLK-06`), verified DPDP Grievance Officer/business details (`BLK-05`), live Docker/DB/provider credentials (`BLK-01`/`BLK-02`), and approved snapshot/`auth-service/` cleanup (`BLK-03`/`BLK-04`).


---

## Update: 23 December 2026 — Remaining Items Post-Remediation
- **User Approval Pending:** Removal of committed `aram-backend/data/aram_db.mv.db` from Git tracking and optional deletion of unused `public/assets/cm_vijay_hero.png`.
- **Live Browser E2E:** Role-based UI click-through across all 4 roles against live local servers (`5173`, `8082`, `8000`) remains recommended before production release.
