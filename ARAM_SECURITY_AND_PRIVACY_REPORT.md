# ARAM Security & Privacy Report

**Date:** 2026-12-23 (Updated after live RBAC, SMTP, Google Auth & Gitleaks checks)  
**Branch:** `release/v1`

---

## 1. Secrets, Tokens & Startup Hardening

| Check | Evidence | Status |
|---|---|---|
| `INTERNAL_API_TOKEN` enforcement (Python AI) | Startup fails with `ValueError` when missing/weak (`ai-service/app/config.py:41`); stale token `aram-secret-token-2026` rejected live with `HTTP 401` | `VERIFIED PASS` |
| `APP_ENCRYPTION_KEY` enforcement (Java Backend) | Startup fails with `IllegalStateException` when missing/fallback (`EncryptionService.java:32`) | `VERIFIED PASS` |
| `.env` excluded from Git | Verified via `git check-ignore e:\ARAM-main\.env` | `VERIFIED PASS` |
| Live Auth & Google Token Rejection | Invalid password `/api/auth/login` → `HTTP 401`; fake token `/api/auth/google` → `HTTP 401` via Google `tokeninfo` (`aud` checked against `GOOGLE_CLIENT_ID`) | `VERIFIED PASS` |
| Cross-Role RBAC (`/api/support/admin/tickets`) | Live check: `CITIZEN` → `403`, `GUIDE` → `403`, `ADMIN` → `200`, `SUPER_ADMIN` → `200` | `VERIFIED PASS` |
| Protected Route Guards (Frontend, logged out) | All dashboard routes + `/super-admin/dashboard` alias redirect cleanly to `/login` | `VERIFIED PASS` |
| Sensitive-Case Guide Isolation (`elo_matcher.py`) | Strict `continue` guards for district/language/capacity/sensitive flags (`12/12` passing) | `VERIFIED PASS` |
| Public Support Form Rate Limiting (`POST /api/support/contact`) | Isolated in `RateLimitingFilter.java` (`rl:contact:<ip>`, `5/min`, dedicated `429` JSON); verified by `RateLimitingFilterTest` | `VERIFIED PASS` |
| Support Form User Email Acknowledgement | `EmailService.sendContactSupportEmailWithResult` sends to `ouraramsupport@gmail.com` only (no auto-reply to sender) | `PARTIALLY VERIFIED` |
| Gitleaks Secret Scan | `5` working-tree hits (`3` gitignored `.env`, `1` `.env.example:44` placeholder, `1` `ProductionSecurityGuardTest.java:19` test fixture); `11` history hits across `108` commits | `FAILED` |
| WhatsApp & SMS Sandbox Silent Success | `WhatsAppService.java:62` & `SmsService.java:122` return `true` in sandbox mode | `FAILED` |
| DPDP Rules / Retention / Breach Plan | Legal review required before real citizen deployment | `NEEDS HUMAN REVIEW` |

---

## 2. Outbox Audit

Verified directly in `aram-backend/target/logs/`:
- `email_outbox.log`: **Live SMTP verified** — `SUP-FD428566`, `SUP-23CE461B`, and retried `SUP-09DE6772` all recorded `STATUS=SENT | TO=o***@gmail.com | NOTE=SMTP 250 OK (attempt 1)`. (Earlier attempt on `SUP-09DE6772` hit transient `UnknownHostException: smtp.gmail.com` and safely preserved `emailStatus: "FAILED"` until retry.)
- `sms_outbox.log`: `STATUS=SANDBOX_DISPATCHED` (Twilio auth verified active Trial; `TWILIO_PHONE_NUMBER` & verified caller IDs missing).
- `whatsapp_outbox.log`: `STATUS=SANDBOX_DISPATCHED` (Meta credentials not configured / skipped).

> **Security Hygiene Reminder:** Rotate the Gmail App Password and Twilio Auth Token in their respective consoles after testing since they were pasted in chat.
