# ARAM Autonomous Browser Test Report

**Date:** 2026-12-23 (Updated after live full-stack pass on `release/v1`)  
**Target URL:** `http://localhost:5173/` (Backend `:8082` seeded with `APP_SEED_ENABLED=true`, AI `:8000`)  
**Browser Tooling:** Built-in browser subagent (`visited_origins: http://localhost:5173`, `blocked_origins: none`) + 168-screenshot headless Edge audit  
**Viewports Tested:** Desktop (`1280x800`), Mobile (`390x844`)

---

## Health Summary

- **Console Errors:** `0`
- **Failed Network Requests (`>= 400` or request error):** `0`
- **Multi-Role Screenshot Audit:** `168` captures across `PUBLIC`, `CITIZEN`, `GUIDE`, `ADMIN`, `SUPER_ADMIN` (light/dark, desktop/mobile) — **`0` unexpected `/login` redirects**, **`0` horizontal overflows**
- **Overall Status:** **`VERIFIED PASS`** (live email, RBAC, crisis detection, negative controls, RAG out-of-scope rejection, mobile nav, and dark-mode fixes verified)

---

## Interactive Live Verification Results

| # | Page / Flow | Result | Evidence |
|---|---|---|---|
| 1 | `/` Desktop (`1280x800`): Hero, logo, helplines (`112`, `181`, `1930`, `15100`, `14416`, `14454`), FAQ (10 items), footer | `PASS` | Rendered cleanly, `0` console errors, `0` failed requests |
| 2 | `/` Zero `"Accredited"` / `"accredited"` wording | `PASS` | `accreditedCount: 0`, `accreditedMatches: []` |
| 3 | `/` Dark mode contrast (`Hero`, action cards, footer, `TrustStrip`) | `PASS` | `Hero`/cards/footer readable; `TrustStrip` `bg-[#FAF8F2]/70` dark override added immediately after pass |
| 4 | `/about` Dark mode | `PASS` | Heading, subtitle, and all 3 cards crisp and readable (no white-on-white) |
| 5 | `/chatbot` `"there is no point in living"` | `PASS` | `SUICIDE_HELPLINE`, `emergency: true`, Tele-MANAS `14416` / `104` + `112`, `0` legal citations; `bg-[#FAF8F5]` bubble dark override added immediately after pass |
| 6 | `/chatbot` `"not wanting to live in a house or city"` | `PASS` | `hasSuicideBannerInDOM: false` (normal legal triage, zero false crisis banner) |
| 7 | `/chatbot` `"What is the penalty under the fictional Mars Spaceship Act 2099?"` | `PASS` | Fail-closed refusal, `citationsCount: 0`, `statutorySectionsCount: 0` |
| 8 | `/super-admin/dashboard` (logged out) | `PASS` | Clean redirect to `/login` (no 404) |
| 9 | Citizen login → `/citizen/dashboard` dark mode (`NALSA Section 12` banner) → sign out | `PASS` | Banner crisp and readable in dark mode; signed out cleanly |
| 10 | Super Admin login → `/superadmin/dashboard` & `/admin/support-inbox` → sign out | `PASS` | Both `SUP-09DE6772` and `SUP-23CE461B` showed `Notification Email Status: SENT`; signed out cleanly |
| 11 | `/` Mobile (`390x844`): horizontal overflow & drawer open/close | `PASS` | `html`/`body`/`nav`/`main`/`footer` width `375.2px` inside `390x844`; drawer opened & closed cleanly |
