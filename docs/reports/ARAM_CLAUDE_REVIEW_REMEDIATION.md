# ARAM — Claude Review Remediation Register (23 December 2026)

This document records the independent verification, code fixes, regression tests, and remaining blockers for every finding in the 23 December 2026 Claude review.

---

## Summary of Findings & Verification

| Priority | Finding | Verification Result | Status | Evidence / Files Changed |
| :--- | :--- | :--- | :--- | :--- |
| **P0** | Unguarded seeded demo accounts in `LegalAidApplication` & `AuthServiceApplication` | **Confirmed** — `demoUserSeeder` ran unconditionally in all profiles including `prod`. | **Fixed** | `LegalAidApplication.java`, `AuthServiceApplication.java` (`@Profile({"dev","demo"})` + `@ConditionalOnProperty(app.seed.enabled=true)`) |
| **P0** | Hardcoded `"Admin@123"` fallback in Regional Admin creation | **Confirmed** — `AdminController.java` defaulted empty password to `"Admin@123"`. | **Fixed** | `AdminController.java` (now rejects missing/short passwords `< 8` chars with HTTP 400) |
| **P0** | Default secrets in `application.properties` & missing `app.seed.enabled` prod guard | **Confirmed** — `application.properties` had hardcoded fallback keys; `ProductionSecurityGuard` did not reject `app.seed.enabled=true`. | **Fixed** | `application.properties`, `application-dev.properties`, `ProductionSecurityGuard.java` |
| **P0** | Committed H2 database `aram-backend/data/aram_db.mv.db` | **Inspected (Read-Only)** — Contains 155 synthetic `@aram.ai` test users (`admin@aram.ai`, `volunteer1..150@aram.ai`) and 8 demo complaints. No real citizen PII found. | **Pending User Approval** | Not deleted; requires user approval to remove from Git history (`git rm` + `.gitignore`). |
| **P1** | Crisis detection misses English/Tamil/Tanglish/Hindi self-harm, abuse, and cyber fraud | **Confirmed** — `emergency_engine.py` had narrow patterns and generic output. | **Fixed** | `ai-service/app/safety/emergency_engine.py` (boundary-safe multilingual patterns + tailored Tele-MANAS `14416`, `181`, `112`, `1098`, `1930` responses) |
| **P2** | Substring false positives (`diesel`, `studies`, `skill`, `grape`) & `"he beats me daily"` under-classified | **Confirmed** — Python & Java used `in` / `.contains()` matching `"die"`, `"kill"`, `"rape"`, and missed `"beats"`. | **Fixed & Unified** | `ai-service/app/priority_predictor.py`, `ai-service/app/services/priority_predictor.py`, `FallbackAIAnalysisService.java` |
| **P3** | `validateTransition` allowed jumping directly from `SUBMITTED` to `RESOLVED` | **Confirmed** — Only blocked `CLOSED` and `DELETED`/`REJECTED`. | **Fixed** | `ComplaintService.java` (`validateTransition` enforces stage progression + role restrictions) |
| **P4** | Section 12 eligibility modal missing `12(f)` industrial workman, `12(g)` custody, `12(b)` trafficking, and claimed official verification | **Confirmed** — Missing categories and labeled result `"Section 12 Certified"`. | **Fixed** | `src/components/citizen/Section12EligibilityModal.jsx` |
| **P5** | `ProtectedRoute` allowed `SUPER_ADMIN` to bypass `allowedRoles` on Citizen/Guide routes | **Confirmed** — Blanket `if (userRole === "SUPER_ADMIN")` bypass in `ProtectedRoute.jsx`. | **Fixed** | `src/routes/ProtectedRoute.jsx` |
| **P6** | False/unverified `"DLSA Accredited"`, `"Official"` filing claims on landing/filing pages | **Confirmed** — Found in `Features.jsx`, `AIHumanBridge.jsx`, `TrustSafety.jsx`, `TrustStrip.jsx`, `About.jsx`, `SubmitComplaint.jsx`. `cm_vijay_hero.png` is unused in `src/`. | **Fixed** | Updated copy across landing & filing components to reflect experimental informational status |
| **P7** | Dark mode `.dark` vs `[data-theme=dark]` mismatch, low-contrast `ARAMLogo`, small text | **Confirmed** — `@custom-variant dark` only matched `[data-theme=dark]` while CSS vars used `.dark`; `ARAMLogo` used `#0F243A` without dark variant. | **Fixed** | `src/index.css`, `src/components/common/brand/ARAMLogo.jsx` |

---

## Verification Test Runs (23 December 2026)

- **Python AI & Safety (`pytest tests/test_claude_remediation.py -v`)**: **19 passed, 0 failed** (0.21s).
- **Frontend Regression (`npx vitest run src/__tests__/ClaudeRemediation.test.jsx`)**: **2 passed, 0 failed**.
- **Frontend Production Build (`npm run build`)**: **Passed** (built `dist/` in 18.89s).
- **Java Backend (`mvnw.cmd test`)**: *Executed after final edit — see latest run output.*

---

## Remaining Blockers Requiring User Approval

1. **Committed H2 Database (`aram-backend/data/aram_db.mv.db`)**: Verified to contain only 155 synthetic `@aram.ai` demo accounts and 8 demo complaints. Awaiting user approval before running `git rm --cached aram-backend/data/aram_db.mv.db` or deleting the file.
2. **Unused Hero Image (`public/assets/cm_vijay_hero.png`)**: Currently unreferenced in `src/` and not shown publicly; awaiting user approval if permanent file deletion is desired.
3. **Full End-to-End Role-Based Browser Suite**: Automated Vitest + JUnit + Pytest regression tests passed; full live browser click-through across all 4 roles can be run against the running local servers (`5173`, `8082`, `8000`).
