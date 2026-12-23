# ARAM Security & Privacy Report

**Date:** 2026-12-23  
**Branch:** `release/v1`

---

## 1. Secrets, Tokens & Startup Hardening

| Check | Evidence | Status |
|---|---|---|
| `INTERNAL_API_TOKEN` enforcement (Python AI) | Startup failed with `ValueError` when missing/weak (`ai-service/app/config.py:41`); stale token `aram-secret-token-2026` rejected with `HTTP 401` | `VERIFIED PASS` |
| `APP_ENCRYPTION_KEY` enforcement (Java Backend) | Startup failed with `IllegalStateException` when missing/fallback (`EncryptionService.java:32`) | `VERIFIED PASS` |
| `.env` excluded from Git | Verified `.gitignore:4:.env` and `.gitignore:5:.env.*` (no secret values printed or committed) | `VERIFIED PASS` |
| Live Auth Rejection (`/api/auth/login`) | Invalid credentials returned real `HTTP 401 Unauthorized` | `VERIFIED PASS` |
| Protected Route Guards (Frontend, logged out) | `/citizen/dashboard`, `/admin/dashboard`, `/guide/dashboard`, `/admin/support-inbox`, `/superadmin/dashboard`, `/citizen/submit-complaint` all redirected to `/login` | `VERIFIED PASS` |
| Sensitive-Case Guide Isolation (`elo_matcher.py`) | Previously ignored `sensitive=True` and returned untrained guides; fixed with strict `continue` guards (`12/12` passing) | `VERIFIED PASS` |
| Public Support Form Rate Limiting (`POST /api/support/contact`) | No `@RateLimiter` or IP throttling found on `ContactController.handleContactForm` (`ContactController.java:42`) | `FAILED` |
| Support Form User Email Acknowledgement | `EmailService.sendContactSupportEmailWithResult` sends only to `mailFrom` (`ouraramsupport@gmail.com` default), not a separate `SUPPORT_EMAIL` env var and not acknowledging the sender | `PARTIALLY VERIFIED` |
| WhatsApp & SMS Sandbox Silent Success | Both `WhatsAppService.java:62` and `SmsService.java:122` return `true` in sandbox mode instead of reporting unconfigured/sandbox status | `FAILED` |
| Live Cross-Account IDOR / WebSocket Auth | Java test suite passed (`67/67`); live browser multi-account IDOR & Python `test_cross_tenant_security.py` (failed `401` due to stale test token) still need re-run with configured token | `PARTIALLY VERIFIED` |
| OCR Prompt-Injection Isolation | `ocr_engine.py` uses local extraction (`rapidocr_onnxruntime`); when `GEMINI_API_KEY` is enabled, ensure OCR text is delimited strictly as untrusted data | `NEEDS HUMAN REVIEW` |
| DPDP Rules / Retention / Breach Plan | Legal review required before real citizen deployment | `NEEDS HUMAN REVIEW` |

---

## 2. Outbox Audit (No Real External Messages Delivered)

Verified directly in `aram-backend/target/logs/`:
- `email_outbox.log`: **Every** email recorded `STATUS=OUTBOX_SIMULATED | NOTE=Mail sender disabled or null JavaMailSender` (types: `PASSWORD_RESET_OTP`, `COMPLAINT_SUBMITTED`, `GUIDE_ASSIGNED`, `GUIDE_NEW_CASE`).
- `sms_outbox.log`: **Every** SMS recorded `STATUS=SANDBOX_DISPATCHED` (`OTP`, `CASE_ALERT`).
- `whatsapp_outbox.log`: **Every** WhatsApp message recorded `STATUS=SANDBOX_DISPATCHED` (`TEXT`).

> **Why `ouraramsupport` receives no emails:** `APP_MAIL_ENABLED` defaults to `false`, and `SPRING_MAIL_USERNAME` / `SPRING_MAIL_PASSWORD` (Gmail App Password) are not set in `.env`.
> **Why WhatsApp & SMS do not deliver to real phones:** `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_ACCESS_TOKEN`, `APP_SMS_PROVIDER`, `TWILIO_*` / `MSG91_*` are not set in `.env`.
