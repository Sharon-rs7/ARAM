# ARAM – Remaining Limitations & Production Gates

**Date:** `2026-12-28`  
This report lists every open limitation, bug, and external blocker preventing ARAM from being declared fully public production-ready today.

---

## 1. Critical Hosting & Configuration Blockers

| # | Limitation / Blocker | Impact | Required Action | Status |
| :--- | :--- | :--- | :--- | :--- |
| 1 | **Public backend & AI not hosted yet** | `https://aram-lyart.vercel.app` is frontend-only; `/api/*` rewrites to `index.html` instead of JSON APIs | Provide VPS/cloud hosting credentials (Render/Railway/Fly/VPS) and wire `VITE_API_BASE_URL`, `VITE_AI_SERVICE_BASE_URL`, or `vercel.json` proxy | **BLOCKED BY CREDENTIALS** |
| 2 | **Docker Desktop daemon unavailable in session** | Updated CPU-only `ai-service` Dockerfile, `core-backend`/`frontend` healthchecks, and clean-volume `aram_user` MySQL startup were validated by `docker compose config` only, not rebuilt/run | Open Docker Desktop (6–8 GiB RAM recommended) and run `docker compose -f docker-compose.prod.yml --env-file .env.production build --pull && up -d` | **NEEDS MY APPROVAL** |
| 3 | **`GEMINI_API_KEY` missing from `.env.production`** | Production AI container would fall back to static/deterministic guidance without Gemini reasoning or Vision OCR fallback | Add `GEMINI_API_KEY` to `.env.production` / secret manager (server-side only, never `VITE_*`) | **BLOCKED BY CREDENTIALS** |
| 4 | **`.env.production` frontend/CORS origins set to `http://localhost`** | Must match real HTTPS public domain before public launch | Set `APP_FRONTEND_URL` & `APP_CORS_ALLOWED_ORIGINS` to production HTTPS URL(s) | **NEEDS MY APPROVAL** |
| 5 | **Live SMS & WhatsApp credentials unconfigured** | `APP_SMS_PROVIDER=MOCK` & `WHATSAPP_ENABLED=false` (both now fail closed returning `false` in `prod`) | Configure Twilio or MSG91 (with DLT template ID) and/or Meta WhatsApp Cloud API if live delivery is required | **BLOCKED BY CREDENTIALS** |
| 6 | **Credential rotation & Gitleaks history review** | Any tokens previously shared in chat (e.g. Gmail App Password, Twilio token) and older historical commit hits must be rotated/audited | Rotate in provider consoles; review full git history prior to making repo public | **NEEDS MY APPROVAL** |
| 7 | **Human legal & DPDP privacy review** | Required before collecting real citizen PII or sensitive domestic-violence records | Review helpline text, disclaimers, statutory wording, and retention/deletion policy with qualified counsel | **NEEDS MY APPROVAL** |

---

## 2. AI & RAG Limitations (Honest Disclosure)

| # | Limitation | Current Behavior | Status |
| :--- | :--- | :--- | :--- |
| 1 | **Semantic dense embeddings disabled / all-zero index** | `ai-service/models/chatbot_retriever.pkl` holds `100 x 384` zero vectors from an earlier Keras 3 failure; `embeddingAvailable: false`, `hasNonZeroEmbeddings: false`. Active retrieval is **`bm25_lexical_fallback`** (explicitly reported by `/health` and responses). | **PARTIALLY VERIFIED** |
| 2 | **Informational templates only (no verified statutory PDFs yet)** | All 100 indexed chunks are `GENERAL_INFORMATIONAL_TEMPLATE` (`LP-001`..`LP-100`, English-only). `hasVerifiedStatute` is honestly `false` and templates never claim `"Verified statutory provision"`. Cross-lingual Hindi-only BM25 queries can miss English templates until dense embeddings are rebuilt. | **PARTIALLY VERIFIED** |
| 3 | **Official corpus ingestion pending** | Official India Code / Gazette PDFs listed in `ARAM_VERIFIED_CORPUS_MANIFEST.md` are awaiting download/pinning and rebuild (`build_index.py` now refuses all-zero writes). | **NEEDS MY APPROVAL** |
| 4 | **High latency on `NO_RELEVANT_SOURCE` Gemini calls** | `HOUSING_NEGATIVE` took `17.3s` and `FICTIONAL_ACT` took `8.5s` (emergency & prompt injection are fast: `5–605 ms`). | **PARTIALLY VERIFIED** |
| 5 | **Deprecated SDK / framework warnings** | `google.generativeai` `FutureWarning` (migrate to `google.genai`) and FastAPI `@app.on_event` deprecation warnings (migrate to `lifespan`). Non-blocking today. | **PARTIALLY VERIFIED** |

---

## 3. UI & Minor Functional Bugs Discovered Live

| # | Issue | Details | Status |
| :--- | :--- | :--- | :--- |
| 1 | **Hardcoded fallback metrics in `TrustStrip.jsx`** | When `/api/public/metrics` fails (as on current frontend-only `https://aram-lyart.vercel.app`), `TrustStrip.jsx` renders `104 / 72 / 32 / 395` under `"ARAM Platform Indicators"` instead of `"—"` or an unavailable state. | **FAILED** |
| 2 | **Complaint ID format mismatch** | Live filing API returned `ARAM-26-TN-CHE-000001`, while `/citizen/history` rendered `ARAM-2026-000001` for the same complaint. | **PARTIALLY VERIFIED** |
| 3 | **Language switcher missing on `/` and `/chatbot`** | EN/TA toggle works on `/login` and `/register` but is not visible on `/` or `/chatbot`. | **PARTIALLY VERIFIED** |
| 4 | **Sign Out on public `/chatbot`** | Clears auth session properly but keeps the browser on `/chatbot` instead of redirecting to `/login`. | **PARTIALLY VERIFIED** |
| 5 | **Mobile hero pills wrap slightly** | On `390x844`, the 3 hero feature pills wrap onto 2–3 lines side-by-side (legible, no horizontal overflow). | **PARTIALLY VERIFIED** |
| 6 | **Live Google Sign-In & real MySQL backup drill** | Google OAuth invalid-token rejection is verified, but interactive production sign-in and clean-volume `aram_user` `mysqldump`/restore drill remain pending. | **PARTIALLY VERIFIED** |
| 7 | **Vite minified chunk size warning** | Production build succeeds cleanly (`33.55s`) with a >500 kB chunk warning; code splitting recommended later. | **PARTIALLY VERIFIED** |
