# ARAM Autonomous Browser Test Report

**Date:** 2026-12-23  
**Target URL:** `http://localhost:5173/`  
**Browser Tooling:** Built-in browser subagent (`visited_origins: http://localhost:5173`, `blocked_origins: none`)  
**Viewports Tested:** Desktop (`1280x800`), Mobile (`390x844`)

---

## Health Summary

- **Console Errors:** `0`
- **Unexpected Failed Network Requests:** `0` (`POST /api/auth/login` intentionally returned `HTTP 401` during invalid-credential check)
- **Overall Status:** **PARTIALLY VERIFIED** (full logged-in multi-role cross-account workflow not run because no demo admin/guide credentials were seeded or injected in this pass)

---

## Interactive Flow & Element Inventory

| Page / Route | Element / Flow | Expected Behavior | Actual Behavior | Status |
|---|---|---|---|---|
| `/` (`1280x800`) | ARAM Logo (`ARAMEmblem`) | Crisp SVG `64x64`, unique gradient IDs | Rendered `viewBox="0 0 64 64"`, unique `aramBg__r_0_` / `aramBg__r_1_` IDs, zero clipping | `VERIFIED PASS` |
| `/` (`1280x800`) | Nav Links & Hero CTAs | Navigate correctly (`Ask ARAM AI`, `File a Grievance`, `Track My Case`, `Sign In`) | All present and routed cleanly | `VERIFIED PASS` |
| `/` (`1280x800`) | Emergency Helplines & Official Portals | Display verified helpline numbers and links | 6 helplines (`112`, `181`, `1930`, `15100`, `14416`, `14454`) and 4 portals (`nalsa.gov.in`, `tele-law.in`, `probono-doj.in`, `cybercrime.gov.in`) visible | `VERIFIED PASS` |
| `/` (`1280x800`) | TrustStrip Copy | No `"Live Civic Registry"` / `"Under DLSA Process"` | Updated live to `"Live ARAM Platform Counts (Student Project)"` and `"In Volunteer Review"` | `VERIFIED PASS` |
| `/` (`1280x800`) | Residual `"Accredited"` Wording | No unverified accreditation claims | `"Accredited"` appeared 6 times in DOM (footer line fixed in `Footer.jsx`; remaining occurrences need copy sweep) | `PARTIALLY VERIFIED` |
| `/` (`1280x800`) | Dark / Light Theme Toggle | Clean contrast on `#11211C` dark background | Switches cleanly, but hero subtitle & secondary CTAs look muted in dark mode | `PARTIALLY VERIFIED` |
| `/` (`390x844`) | Mobile Hamburger Drawer | Opens/closes with no horizontal overflow | Drawer opens/closes cleanly; body width `375.2px`, `wideMainChildren: []` | `VERIFIED PASS` |
| `/login` | Empty Form Submit | Prevent submit, show validation | Native HTML5 tooltip `"Please fill out this field."`; no API request sent | `VERIFIED PASS` |
| `/login` | Invalid Credentials (`fake@example.com`) | Reject with real backend 401 | `POST /api/auth/login` → `HTTP 401`, red alert `"Invalid username or password"` | `VERIFIED PASS` |
| `/forgot-password` | Recovery Page | Render reset form | Renders `"Reset Password"` with email/mobile OTP field | `VERIFIED PASS` |
| `/register` | Registration Page | Render form without official claim | Renders cleanly; old badge `"OFFICIAL CIVIC REGISTRATION"` subsequently fixed in `RegisterForm.jsx` & `LanguageContext.jsx` | `PARTIALLY VERIFIED` |
| `/#contact` | Support Form (`QA Audit Bot`) | Persist in DB, report honest `emailStatus` | `POST /api/support/contact` → `HTTP 200`, `referenceCode: "SUP-7C9D8449"`, `ticketId: 1`, `emailStatus: "FAILED"` (honest!) | `VERIFIED PASS` |
| `/citizen/dashboard`, `/admin/dashboard`, `/guide/dashboard`, `/admin/support-inbox`, `/superadmin/dashboard` | Logged-out Direct URL Access | Redirect to `/login` | All 5 redirected immediately to `/login` | `VERIFIED PASS` |
| `/super-admin/dashboard` | Hyphenated Path Variant | Redirect or 404 | Renders `404 Page Not Found` (actual route is `/superadmin/dashboard`) | `PARTIALLY VERIFIED` |
| `/citizen/submit-complaint` | Logged-out Access | Redirect to `/login` | Redirected cleanly to `/login` (voice auto-detect button removal verified in source + build; live logged-in click test pending citizen login) | `PARTIALLY VERIFIED` |
| `/chatbot` | Guest AI Chat & Voice | Accessible logged out, shows disclaimer | Renders `ARAM AI`, disclaimer banner, and voice mic control; zero console errors | `VERIFIED PASS` |
| Authenticated Multi-Role E2E | Citizen/Guide/Admin/Super Admin CRUD & IDOR | Cross-account isolation verified in browser | Not executed in browser this session (no seeded prod credentials) | `NEEDS HUMAN REVIEW` |
