# ARAM – Vercel Frontend Connection Guide

**Date:** `2026-12-28`  
**Current Production URL:** `https://aram-lyart.vercel.app`  
**Current Problem (Verified Live):** `GET https://aram-lyart.vercel.app/api/public/metrics` currently returns `HTTP 200 text/html` (`index.html`), because `vercel.json` rewrites `/(.*)` → `/index.html` and no Railway backend URL is configured in Vercel Environment Variables yet.

---

## 1. How Frontend URL Resolution Works (Verified from Source)

- **`src/services/api.js:10-20`**:
  - If `VITE_API_BASE_URL` / `VITE_AUTH_SERVICE_BASE_URL` is **missing**, starts with `/`, or contains `localhost`/`127.0.0.1`, it falls back to relative **`/api`** (which hits Vercel's SPA rewrite!).
  - When set to an absolute HTTPS URL (e.g., `https://aram-backend-production.up.railway.app/api`), Axios sends all REST calls directly to Railway over HTTPS.
- **`src/context/NotificationContext.jsx:158-159` & `src/components/guide/CaseChatPanel.jsx:168-169`**:
  - Constructs `${import.meta.env.VITE_WS_URL}/ws/updates?ticket=...`.
  - Therefore `VITE_WS_URL` **must** be `wss://<railway-backend-domain>` with **no trailing slash and no `/ws` suffix**!
- **`src/components/common/DemoHealthPanel.jsx:43`**:
  - The **only** file referencing `VITE_AI_SERVICE_BASE_URL`. All real citizen AI requests (`/api/ai/case-assistant`, `/api/ai/analyze-complaint`, etc.) route securely through **`aram-backend`**. Leave `VITE_AI_SERVICE_BASE_URL` unset so `aram-ai` stays private on Railway.
- **`src/components/common/auth/GoogleAuthModal.jsx:14`**:
  - Uses `VITE_GOOGLE_CLIENT_ID` (must match backend `GOOGLE_CLIENT_ID`).
- **`src/components/common/Footer.jsx:6` & `src/components/common/landing/Contact.jsx:77`**:
  - Uses `VITE_SUPPORT_EMAIL` (fallback: `ouraramsupport@gmail.com`).

---

## 2. Exact Vercel Environment Variables to Set (After Railway Step 4)

Open **Vercel Dashboard → Project `aram` → Settings → Environment Variables** (Target: **Production**, and optionally **Preview**):

| Variable Name | Exact Value to Enter | Secret? |
| :--- | :--- | :---: |
| `VITE_API_BASE_URL` | `https://<YOUR-RAILWAY-BACKEND-DOMAIN>/api` | No (Public) |
| `VITE_AUTH_SERVICE_BASE_URL` | `https://<YOUR-RAILWAY-BACKEND-DOMAIN>/api` | No (Public) |
| `VITE_WS_URL` | `wss://<YOUR-RAILWAY-BACKEND-DOMAIN>` | No (Public) |
| `VITE_USE_MOCKS` | `false` | No (Public) |
| `VITE_GOOGLE_CLIENT_ID` | `<YOUR-GOOGLE-OAUTH-CLIENT-ID>.apps.googleusercontent.com` | No (Public) |
| `VITE_SUPPORT_EMAIL` | `ouraramsupport@gmail.com` *(or your production support inbox)* | No (Public) |

> **Critical:** Do **NOT** put `GEMINI_API_KEY`, `INTERNAL_API_TOKEN`, `JWT_SECRET`, `APP_ENCRYPTION_KEY`, DB/Redis/Mongo passwords, SMTP passwords, or Twilio/WhatsApp tokens in Vercel!

### Check Backend & Google Console Match
1. On **Railway → `aram-backend` → Variables**, verify:
   - `APP_FRONTEND_URL=https://aram-lyart.vercel.app`
   - `APP_CORS_ALLOWED_ORIGINS=https://aram-lyart.vercel.app` *(if you also use Vercel Preview URLs, add exact origins separated by commas — never use wildcard `*` with credentials!)*
2. In **Google Cloud Console → APIs & Services → Credentials → your OAuth 2.0 Web Client**:
   - Under **Authorized JavaScript origins**, ensure `https://aram-lyart.vercel.app` is listed.

---

## 3. Redeploy on Vercel (Required!)

`VITE_*` variables are baked in at **build time** by Vite — saving them alone does **not** update the live site.
1. Go to **Vercel Dashboard → Deployments**.
2. Click **`...`** on the latest Production deployment → **Redeploy** (leave "Use existing Build Cache" **unchecked** so new env vars are picked up cleanly).
3. Wait for build status **Ready**.

---

## 4. `vercel.json` Check

Current [vercel.json](../../vercel.json) includes SPA rewrite + security headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `X-XSS-Protection: 1; mode=block`, immutable caching for `/assets/*`).
- When using absolute `VITE_API_BASE_URL` pointing to Railway, **no changes to `vercel.json` are required**.
- *(Optional alternative: you could proxy `/api/*` via `vercel.json` rewrites, keeping relative `/api` — NOT recommended over direct `VITE_API_BASE_URL` because WebSockets `/ws/updates` require connecting directly to Railway anyway.)*

---

## 5. Post-Connection Verification Checklist

1. Open `https://aram-lyart.vercel.app/` with **DevTools → Network** open:
   - `GET https://<railway-backend-domain>/api/public/metrics` → `HTTP 200`, `Content-Type: application/json` (NO `text/html`!).
   - Zero CORS errors in **Console**.
2. Register a synthetic test citizen on `/register` → sign in on `/login`.
3. Submit a synthetic complaint → reload `/citizen/history` → verify persistence.
4. Check `/chatbot` → verify real AI response & crisis helpline trigger (`181` / `112`).
5. Check **DevTools → Network → WS** → verify `wss://<railway-backend-domain>/ws/updates?ticket=...` upgrades to `101 Switching Protocols`.
6. Verify mobile viewport (`390x844`) renders cleanly.

| Check | Status |
| :--- | :--- |
| Frontend env var names verified from `src/` | **VERIFIED PASS** |
| Current Vercel site serves HTTPS SPA | **VERIFIED PASS** |
| Current Vercel site connected to live backend | **FAILED** (pending Railway deploy + Vercel env vars) |
| Vercel env var update & redeploy | **NEEDS MY APPROVAL** |
