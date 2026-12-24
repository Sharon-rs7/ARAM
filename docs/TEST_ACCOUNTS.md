# ARAM Role Accounts & Local Testing Guide

> **Security Notice:** Never commit real personal emails or passwords to this repository. Keep all real bootstrap credentials strictly inside your local, gitignored `.env` file.

## One Login Page, Role-Based Dashboards

Everyone signs in at `/login` with their email and password. There is **no role selector** on the login form. The server reads the role from the account record and opens the matching dashboard:

| Role | How Created | Dashboard |
| :--- | :--- | :--- |
| **Citizen** (`CITIZEN`) | Self-registration or Google Sign-In | `/citizen/dashboard` |
| **Legal Guide** (`HELPER`) | Invited by a District Admin (same district only), sets own password via link, then verified | `/guide/dashboard` |
| **District Admin** (`ADMIN`) | Invited by a Super Admin (up to 2 active per district: primary + backup) | `/admin/dashboard` |
| **Super Admin** (`SUPER_ADMIN`) | Bootstrapped from private environment variables only | `/superadmin/dashboard` |

## Setting Up Super Admins Locally

In your local `.env` file (gitignored — never commit):

```env
SUPERADMIN_EMAILS=<owner-email-1>,<owner-email-2>
SUPERADMIN_PASSWORD=<strong-temporary-password>
```

On startup:
- Each email in `SUPERADMIN_EMAILS` is created as an active `SUPER_ADMIN` with `forcePasswordChange=true`, so each owner must set their own password on first login.
- If an email already exists with a **different role**, startup stops with a conflict error instead of silently skipping or overwriting.
- You cannot disable the last active `SUPER_ADMIN`.

## Case Dispatch Workflow

1. **Citizen** submits a case → `SUBMITTED`.
2. **District Admin** assigns a verified, **On Duty** (`AVAILABLE`) guide in the same district → `ASSIGNED` (`PENDING_ACCEPTANCE`).
3. **Guide** sees only a redacted preview before accepting (`category`, `district`, `language`, `urgency`, response deadline). Full details and citizen name unlock **only after** `POST /api/helper/cases/{id}/accept`.
4. If the guide **declines** (`POST /api/helper/cases/{id}/decline` with a required reason) or doesn't respond before timeout (`DISPATCH_TIMEOUT_MINUTES_NORMAL` default `120`, `DISPATCH_TIMEOUT_MINUTES_URGENT` default `30`), the case automatically returns to the District Admin's attention queue (`GET /api/admin/queue/attention`).
5. **Disabling a guide** bumps their `tokenVersion` (immediately revoking existing sessions), sets them off duty, and returns their open cases to the district queue.
6. Districts with no active District Admin or no available verified guide appear in `GET /api/admin/superadmin/attention` (counts only — no routine citizen case text).
