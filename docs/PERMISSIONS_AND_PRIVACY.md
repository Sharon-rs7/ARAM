# ARAM — Role & District Permissions, Encryption at Rest, and Privacy Draft

> **Draft Notice:** This document is a technical specification and draft privacy/DPDP policy prepared for legal review before any public launch.

---

## 1. Role & District Permission Matrix

| Capability / Resource | `CITIZEN` | `HELPER` (Legal Guide) | `ADMIN` (Regional) | `ADMIN` (`GLOBAL`) / `SUPER_ADMIN` |
| :--- | :--- | :--- | :--- | :--- |
| Submit / view own complaints | Own only | Assigned cases only | Own district only | All districts |
| Update complaint status | Reopen / close own | Assigned cases (stage rules enforced) | Own district (stage rules enforced) | All districts (stage rules enforced) |
| Case chat & notes | Own cases only | Assigned cases only | Own district only | All districts |
| Assign Legal Guide | Denied (`403`) | Denied (`403`) | Own district | All districts |
| Sensitive / Women-Safety cases | Own cases | Assigned & `womenSupportTrained` / `canHandleSensitiveCases` | Own district | All districts |
| Support inbox (`/api/support/admin/**`) | Denied (`403`) | Denied (`403`) | Allowed | Allowed |
| Statewide analytics & Admin management | Denied (`403`) | Denied (`403`) | Denied (`403`) | `SUPER_ADMIN` only |
| Frontend routes (`/citizen/*`, `/guide/*`, `/admin/*`, `/superadmin/*`) | `/citizen/*` only | `/guide/*` only | `/admin/*` only | `/admin/*` + `/superadmin/*` (strictly blocked from `/citizen/*` & `/guide/*`) |

---

## 2. Encryption at Rest (Server-Side AES-GCM-256)

ARAM uses **server-side encryption at rest** (`EncryptionService` + JPA `EncryptedStringConverter`, AES-GCM-256 with random 12-byte IV per write). It is **not** end-to-end encryption (the backend server holds `APP_ENCRYPTION_KEY` to decrypt for authorized users and AI triage).

Encrypted model fields:
- `Complaint`: title, description, transcribed text, legal opinion, citizen opinion, additional details.
- `CaseMessage`: chat message text.
- `LegalGuideCaseNote`: guide case notes.
- `DocumentVerificationResult`: extracted OCR text and verification details.
- `CaseActionPlan`: action plan steps and notes.

---

## 3. Draft DPDP Readiness (For Legal Review)

- **Consent:** Plain-language consent notice required before grievance submission (`disclaimerAccepted`), explaining that ARAM is a student-built informational guide and not an official government filing portal.
- **Access, Correction & Deletion:** Citizens can view and update profile details (`/api/users/me`) and submit correction/deletion requests via the Support Inbox (`/api/support/contact`).
- **Retention:** Active case records retained until resolution/closure; draft retention rules (e.g., auto-purge unsubmitted drafts and closed logs on defined schedules) require legal sign-off prior to production.
- **Children's Data:** Users under 18 should not register independently; child-protection queries are routed immediately to **Childline 1098**.
