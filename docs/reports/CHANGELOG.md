# ARAM — Consolidated Changelog

## [release/v1] — 2026-12-23

### Security & Onboarding
- Removed unguarded demo seeding in `LegalAidApplication.java` and `DataInitializer.java`; gated all demo seeding behind `app.seed.enabled=true` in non-production profiles.
- Removed personal emails from `DataInitializer.java` and removed `"Admin@123"` / `"Helper@123"` / `"AramVol@"` hardcoded passwords.
- Removed hardcoded fallback `APP_ENCRYPTION_KEY` and `INTERNAL_API_TOKEN` values; startup now fails closed when missing regardless of profile.
- Switched admin-created guides (`POST /api/admin/helpers`) to the invitation link flow (`POST /api/admin/helpers/invite`) with `EmailService.isMailConfigured()` check (`503 MAIL_NOT_CONFIGURED` when unconfigured).
- Enforced `forcePasswordChange` in `JwtFilter` (HTTP `403 FORCE_PASSWORD_CHANGE_REQUIRED`), cleared it on password reset, invitation acceptance, and password change, and added `ChangePasswordRequired.jsx`.
- Removed `SUPER_ADMIN` blanket bypass in `ProtectedRoute.jsx` so `SUPER_ADMIN` cannot access `CITIZEN`/`GUIDE`-only routes.

### Safety, Triage & Legal Trust
- Replaced substring matching with Unicode-aware word/phrase-boundary matching in `emergency_engine.py`, `priority_predictor.py`, `services/priority_predictor.py`, `intent_classifier.py`, and `FallbackAIAnalysisService.java`.
- Normalized curly apostrophes (`’`, `‘`) in `emergency_engine.py` and added Hinglish/Hindi/Tanglish crisis expressions (`"I can't go on anymore"`, `"mujhe marna hai"`, `"என்னை கொல்ல போகிறார்"`, etc.).
- Enforced stage progression and role checks in `ComplaintService.validateTransition`.
- Updated `Section12EligibilityModal.jsx` with Sec. 12(b), 12(f) (industrial workman), and 12(g) (person in custody), labeled as self-declared pending DLSA verification.
- Removed unverified `"DLSA Accredited"` and `"Official Grievance & Redressal Registry"` claims across English, Tamil, and Hindi, and added links to Tele-MANAS (`14416`), Tele-Law (`14454`), NALSA, and Nyaya Bandhu.

### Support, Privacy, Design & Cleanup
- Added SQL-backed `SupportTicket` (`V17__create_support_tickets_table.sql`), real async `PENDING -> SENT/FAILED` email tracking, retry/status endpoints, and `SupportInbox.jsx` (`/admin/support-inbox`).
- Added regional admin district scoping to `CaseCommunicationService` chat access.
- Fixed `@custom-variant dark` and `.dark` / `[data-theme="dark"]` + `ARAMLogo.jsx` contrast in `index.css`.
- Removed `aram-backend/data/aram_db.mv.db`, `aram-backend/.tools/`, `public/assets/cm_vijay_hero*.png`, and legacy unused `auth-service/`.
- Added `SECURITY.md`, `CONTRIBUTING.md`, `docs/PERMISSIONS_AND_PRIVACY.md`, and updated `README.md` with honest student-project framing.
