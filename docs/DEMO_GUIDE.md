# ARAM Student Demo Guide & Honest Limitations

> **Honest Notice:** ARAM is an experimental **student project** for legal information, grievance intake, and volunteer guide coordination. It is **not** an official government portal, does **not** file court/police complaints, and is **not** a substitute for a qualified lawyer.

## Demo Environment Setup (No Secrets in Git)

Configure real credentials strictly in your local, gitignored `.env` file:

```env
SUPERADMIN_EMAILS=<owner-1-email>,<owner-2-email>
SUPERADMIN_PASSWORD=<temporary-password>
APP_MAIL_ENABLED=true
SPRING_MAIL_USERNAME=<your-smtp-email>
SPRING_MAIL_PASSWORD=<your-smtp-app-password>
```

> **Security Reminder:** Rotate any Gmail/Twilio credentials that were ever pasted into chat or logs before presenting or deploying.

## Recommended End-to-End Demo Journey

Use **made-up complaints only** during the presentation:

1. **Super Admin Login** (`/login`) → signs in with bootstrap credentials, updates temporary password on first login, lands on `/superadmin/dashboard`.
2. **Invite District Admin** → clicks **Invite District Admin** (sends clickable activation email + shows backup copyable link banner).
3. **District Admin Activation** → opens `/activate-account?token=...`, sets own password, signs in to `/admin/dashboard`.
4. **Admin Invites Helper / Guide** → invites a Legal Guide strictly for their own district; guide sets own password and gets verified.
5. **Citizen Submits Case** → signs up on `/register`, completes profile, submits a sample complaint (or chats with ARAM AI at `/chatbot`).
6. **Admin Assigns On-Duty Guide** → assigns an active, verified, **On Duty** guide in the same district.
7. **Guide Previews, Accepts & Resolves** → sees redacted preview before accept (`category`, `district`, `language`, `urgency`), clicks **Accept** to unlock details, replies in in-app chat (no phone numbers shared), and resolves the case.
8. **Citizen Sees Update** → refreshes `/citizen/history` and sees the live status and resolution.

## Known Limitations (Next Version)

- Live SMS/WhatsApp delivery requires active Twilio/MSG91/Meta production credentials (sandboxed in dev).
- Google Sign-In over local Wi-Fi IPs (`10.x.x.x:5173`) requires adding the origin in Google Cloud Console; use email/password over LAN.
- Browser microphone input on mobile requires HTTPS (`VITE_ENABLE_SSL=true`).
- Default AI chatbot uses local rule-based + RAG guidance when `GEMINI_API_KEY` is not set.
- Full legal review, SLA escalation staffing, and production database backup automation are required before any real-world citizen use.
