# ARAM — Deployment Readiness & Security Checklist

**Date:** 2026-12-23  
**Branch:** `release/v1` ([PR #4](https://github.com/Sharon-rs7/ARAM/pull/4) — **do not merge or deploy**)  
**Hackathon Demo Verdict:** **READY WITH LIMITATIONS**  
**Production Deployment Verdict:** **NO-GO**

This checklist consolidates the former root `ARAM_DEPLOYMENT_READINESS.md` and `ARAM_SECURITY_AND_PRIVACY_REPORT.md`.

---

## 1. Security & Hardening Checklist

| Check | Evidence | Status |
| :--- | :--- | :--- |
| Fail-closed `INTERNAL_API_TOKEN` (Python AI) | Startup fails when missing/weak (`ai-service/app/config.py`); stale token rejected (`HTTP 401`) | `VERIFIED PASS` |
| Fail-closed `APP_ENCRYPTION_KEY` (Java Backend) | Startup fails when missing/fallback (`EncryptionService.java`) | `VERIFIED PASS` |
| `.env` gitignored & untracked | Confirmed via `git check-ignore .env` | `VERIFIED PASS` |
| Auth & Google invalid-token rejection | Invalid password `/api/auth/login` → `401`; fake token `/api/auth/google` → `401` via Google `tokeninfo` | `VERIFIED PASS` |
| Cross-role RBAC (`/api/support/admin/tickets`) | Live: `CITIZEN` → `403`, `GUIDE` → `403`, `ADMIN` → `200`, `SUPER_ADMIN` → `200` | `VERIFIED PASS` |
| Protected route guards (logged out) | All role dashboards + `/super-admin/dashboard` redirect cleanly to `/login` | `VERIFIED PASS` |
| Sensitive-case guide isolation (`elo_matcher.py`) | Strict `continue` guards for district/language/capacity/sensitive flags (`12/12` pass) | `VERIFIED PASS` |
| Public contact rate limiting (`POST /api/support/contact`) | Dedicated `rl:contact:<ip>` bucket (`5/min`, `429` JSON) in `RateLimitingFilter.java` + `RateLimitingFilterTest` | `VERIFIED PASS` |
| Contact form sender auto-acknowledgement | Sends only to configured support mailbox (no auto-reply to sender yet) | `PARTIALLY VERIFIED` |
| WhatsApp & SMS sandbox silent success | `WhatsAppService.java` & `SmsService.java` return `true` in sandbox mode | `FAILED` |
| Gitleaks (PR branch `origin/main..HEAD`) | **`0` leaks** across `22` commits (`GL_BRANCH_EXIT=0`) and PR #4 `secret-scan` `success` | `VERIFIED PASS` |
| Gitleaks (full 108-commit history) | `11` historical `generic-api-key` hits in older commits — audit & rotate any real historical key | `NEEDS REVIEW` |
| Rotate credentials previously shared in chat | Rotate Gmail App Password (`SPRING_MAIL_PASSWORD`) and Twilio Auth Token (`TWILIO_AUTH_TOKEN`) directly in their consoles (never paste secrets in chat) | `ACTION REQUIRED` |
| OCR prompt-injection isolation (when Gemini enabled) | Local RapidOCR runs offline; delimit untrusted OCR text strictly before enabling Gemini Vision | `NEEDS HUMAN REVIEW` |
| Legal & DPDP privacy/retention review | Required before accepting real citizen data | `NEEDS HUMAN REVIEW` |

---

## 2. Integration Verification & Required `.env` Variables

Set all values directly in your local gitignored `.env` (or secret manager in production). **Do not paste secret values into chat or commit them to git.**

| Integration | Status | `.env` Variables to Set |
| :--- | :--- | :--- |
| **Support Email (Gmail SMTP)** | `VERIFIED PASS` | `APP_MAIL_ENABLED`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` (verified `SENT` / `SMTP 250 OK` to support mailbox) |
| **Google Login (Backend)** | `UNVERIFIED` (live click pending) | `GOOGLE_CLIENT_ID` (must match `VITE_GOOGLE_CLIENT_ID`; invalid token rejected with `401`, interactive sign-in not yet tested) |
| **SMS (Twilio or MSG91)** | `UNVERIFIED` | `APP_SMS_PROVIDER=TWILIO`, `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_PHONE_NUMBER` *(or `MSG91`: `MSG91_AUTH_KEY`, `MSG91_SENDER_ID`, `MSG91_TEMPLATE_ID`)* |
| **WhatsApp Cloud API (Meta)** | `UNVERIFIED` | `WHATSAPP_ENABLED`, `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_ACCESS_TOKEN` |
| **MySQL Backup & Restore** | `UNVERIFIED` | `DB_USERNAME`, `DB_PASSWORD`, `DB_NAME` *(plus update old path/port in `scripts/backup_database.ps1`)* |
| **Production Bootstrap Super Admin** | `UNVERIFIED` | `SUPERADMIN_EMAIL` (or `SUPERADMIN_EMAILS`), `SUPERADMIN_PASSWORD`, `APP_SEED_ENABLED=false` |
| **Cloud Speech STT (Optional)** | `UNVERIFIED` | `DEEPGRAM_API_KEY` *(or install `faster-whisper` in `ai-service`)* |
| **Vision OCR / Gemini LLM (Optional)** | `UNVERIFIED` | `GEMINI_API_KEY` *(printed images already work offline via `rapidocr-onnxruntime`)* |
| **Bhashini Indic API (Optional)** | `UNVERIFIED` | `BHASHINI_API_KEY` |

---

## 3. Pre-Production Gate Checklist

- [x] Backend, frontend, and AI automated test suites pass on `release/v1` (see [Test Report](TEST_REPORT.md))
- [x] PR #4 CI passes (`secret-scan`, `backend-tests`, `frontend-build-and-test`, `ai-service-tests`)
- [x] Multi-role RBAC & browser dark/light/mobile audit completed
- [x] Live SMTP support email delivery verified
- [ ] Live interactive Google Sign-In verified in browser
- [ ] Live SMS delivery verified (Twilio or MSG91)
- [ ] Live WhatsApp Cloud API delivery verified
- [ ] Real `mysqldump` backup & restore drill verified against a scratch database
- [ ] Fix `scripts/backup_database.ps1` hardcoded path/port/credentials
- [ ] Audit/clean historical Gitleaks hits & rotate any previously shared tokens
- [ ] Legal review of statutory wording, Section 12 eligibility text, and DPDP data retention
- [ ] Explicit human approval to merge `release/v1` → `main` or deploy

See also: [Test Report](TEST_REPORT.md) · [Hackathon Evaluation](HACKATHON_EVALUATION.md) · [Security Policy](../../SECURITY.md)
