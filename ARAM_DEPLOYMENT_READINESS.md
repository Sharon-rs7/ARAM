# ARAM Deployment Readiness Report

**Date:** 2026-12-23 (Updated after live integration & full-stack audit)  
**Branch:** `release/v1`  
**Hackathon Demo Verdict:** **READY WITH LIMITATIONS**  
**Production Deployment Verdict:** **NO-GO**

---

## 1. Automated Tests & Build Summary

| Layer | Command | Result | Status |
|---|---|---|---|
| Java Backend (Spring Boot) | `.\mvnw.cmd test -q` | Passed (`exit 0`, including `RateLimitingFilterTest`) | `VERIFIED PASS` |
| Frontend Unit/Component (Vitest) | `npx vitest run --pool=forks --maxWorkers=1` | `8` test files, `26` passed, `0` failed | `VERIFIED PASS` |
| Frontend Production Build (Vite) | `npm run build` | Clean production build (note: chunk size warning >500 kB on `PieChart` / `index`) | `VERIFIED PASS` |
| Python AI CI Suite (`tests/`) | `python -m pytest tests/ -q` | **`351 passed, 0 failed`** in `52.18s` | `VERIFIED PASS` |
| Python Emergency Held-Out | `python -m pytest tests/test_emergency_heldout.py -v` | **`35 passed in 0.15s`** (4 languages + 8 housing/city negative controls) | `VERIFIED PASS` |
| Python RAG / Security / Language Regression | `pytest tests/rag/ test_cross_tenant_security.py test_elo_matcher.py test_emergency_heldout.py training/test_language_regression.py -q` | **`103 passed, 0 failed`** (`test_e2e_lifecycle.py` cleared `401`; has obsolete V2 `DATA_REQUIRED` assertions) | `VERIFIED PASS` |
| Live Multi-Role RBAC & API Audit | `verify_live_backend.py` + `verify_live_ai.py` | All 4 logins `200`, RBAC `403`/`403`/`200`/`200`, invalid auth/Google `401`, live crisis `7/7`, live RAG `3/3` | `VERIFIED PASS` |
| Live Browser Verification | Built-in browser subagent + 168-screenshot Edge audit | `0` console errors, `0` failed requests, `0` mobile overflow, `0` unexpected redirects | `VERIFIED PASS` |
| Gitleaks Secret Scan | `gitleaks detect --source . --redact` | `5` working-tree hits (`3` gitignored `.env`, `1` `.env.example:44` placeholder, `1` `ProductionSecurityGuardTest.java:19` test fixture); `11` history hits across `108` commits | `FAILED` |
| MySQL Backup & Restore | `mysql.exe` / `mysqldump.exe` | `MySQL80` service running; passwordless `root` rejected with `ERROR 1045`; `DB_PASSWORD` missing | `BLOCKED` |
| GitHub Actions CI on `release/v1` | `.github/workflows/ci.yml` | Triggers only on `main`/`develop` (push/PR); `gh` CLI not installed | `BLOCKED` |

---

## 2. Live Integration Status & Remaining Environment Variables

| Integration | Status | Notes / Required Env Vars |
|---|---|---|
| **Support Email (Gmail SMTP)** | `VERIFIED PASS` | `APP_MAIL_ENABLED=true`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` set locally in gitignored `.env`. Tickets `SUP-09DE6772` & `SUP-23CE461B` verified `SENT` (`SMTP 250 OK`). |
| **Google Login (Backend Verification)** | `PARTIALLY VERIFIED` | `GOOGLE_CLIENT_ID` set matching `VITE_GOOGLE_CLIENT_ID`; invalid token rejected with `401` via Google `tokeninfo`. Real browser OAuth sign-in requires interactive click on `/login`. |
| **Twilio SMS** | `BLOCKED` | `TWILIO_ACCOUNT_SID` & `TWILIO_AUTH_TOKEN` verified (`active` Trial account), but `TWILIO_PHONE_NUMBER` is missing (`0` trial numbers & `0` verified caller IDs yet). |
| **WhatsApp Cloud API** | `BLOCKED` | Skipped — requires `WHATSAPP_ENABLED=true`, `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_ACCESS_TOKEN`. |
| **Cloud Speech / Vision OCR / Bhashini** | `BLOCKED` | Optional: `DEEPGRAM_API_KEY`, `GEMINI_API_KEY`, `BHASHINI_API_KEY` (local RapidOCR ONNX works offline). |
| **MySQL Backup & Restore** | `BLOCKED` | Provide `DB_USERNAME`, `DB_PASSWORD`, and `DB_NAME` (default `aram_db`). |

---

## 3. Actions Requiring User Approval Before Production

1. **Rotate Shared Secrets:** Rotate the Gmail App Password and Twilio Auth Token after testing since they were pasted in chat.
2. **Gitleaks History Review:** Review the `11` historical `generic-api-key` findings and adjust placeholders/allowlist or rewrite history if any real credential ever existed.
3. **Production DB & Backups:** Confirm MySQL/Mongo/Redis production hosts and execute a verified `mysqldump` + restore drill.
4. **Legal & Compliance Review:** Qualified legal review of statutory explanations, Section 12 wording, and DPDP retention/privacy policy.
5. **Merge / Deploy Decision:** Stay on `release/v1` — no merge to `main` and no deployment until approved.
