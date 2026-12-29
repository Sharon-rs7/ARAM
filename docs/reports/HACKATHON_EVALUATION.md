# ARAM Hackathon Evaluation Report

**Date:** 2026-12-23  
**Branch:** `release/v1` ([PR #4](https://github.com/Sharon-rs7/ARAM/pull/4) — **do not merge or deploy**)  
**Evaluator Mode:** Strict, skeptical, evidence-driven hackathon judging panel

> **Note:** This rubric reflects the initial baseline audit snapshot (prior to the subsequent `BUG-005`/`BUG-007`/`BUG-009`–`BUG-015` fixes). For the **latest** automated test results, PR #4 CI status, live SMTP/RBAC/browser evidence, and `UNVERIFIED` integrations (SMS, WhatsApp, MySQL restore, live Google sign-in), see [TEST_REPORT.md](TEST_REPORT.md) and [DEPLOYMENT_CHECKLIST.md](DEPLOYMENT_CHECKLIST.md).

---

## Final Verdicts

- **Hackathon Demonstration Verdict:** **READY WITH LIMITATIONS**
- **Production Deployment Verdict:** **NO-GO**

> A hackathon demonstration approval never implies production deployment approval. External credentials (SMTP, WhatsApp, SMS, Gemini, Deepgram, Bhashini), RAG out-of-scope rejection, and live database/backup verification remain open.

---

## Weighted Rubric Score (Evidence-Only)

| Category | Weight | Score | Evidence-Backed Justification |
|---|---:|---:|---|
| Problem clarity and social impact | 15 | **13** | Clear civic legal-aid intake & triage problem for Tamil Nadu citizens; honest student-project framing improved, emergency helplines (112, 181, 1930, 15100, 14416, 14454) visible on `/`. |
| Innovation and uniqueness | 15 | **10** | Multilingual triage + local ONNX OCR + Elo/capability-aware volunteer matching + safety interceptor go beyond a plain chatbot; however Deepgram/Bhashini/Gemini live cloud APIs are unconfigured in this environment. |
| Technical implementation | 20 | **13** | Java Spring Boot (`67/67` tests passing), FastAPI AI service, React/Vite (`26/26` Vitest passing, clean `npm run build`), enforced `INTERNAL_API_TOKEN` & `APP_ENCRYPTION_KEY`. Deducted for broken RAG fallback relevance, stale `401` AI test files, and unconfigured mail/SMS/WhatsApp. |
| AI accuracy and usefulness | 15 | **8** | Priority & safety interceptor verified (`diesel/studies/skill/grape` -> `MEDIUM`, suicidal/domestic-violence English/Tamil/Hindi -> `CRITICAL`, `/chat/ask` suicide intercept `emerg=True`). Deducted for `/chat/ask` citing 5 irrelevant chunks for fictional "Mars Spaceship Act 2099", wrong top-1 hit for Section 12, and unpaid salary mapped to "Unfair Dismissal". |
| User experience and accessibility | 10 | **7** | Clean emerald/gold logo (`ARAMEmblem`), responsive mobile drawer (`390x844`, zero overflow), removed clunky language/auto-detect button bar from `SubmitComplaint.jsx`. Deducted for muted dark-mode contrast on hero subtitle/secondary CTAs and remaining "Accredited" copy outside `Footer`/`Register`. |
| Security and privacy | 10 | **7** | Protected routes redirect to `/login`, invalid login returns real `401`, hardcoded `INTERNAL_API_TOKEN` rejected (`401`), `EncryptionService` refuses hardcoded fallback key, Elo matcher now enforces sensitive-case & district/language/capacity filters (`12/12` passing). Deducted for missing rate limit on public `POST /api/support/contact` and untested live cross-account IDOR in browser. |
| Working end-to-end demonstration | 10 | **7** | Landing page, auth validation, contact form SQL persistence (`SUP-7C9D8449`), `/chatbot` emergency intercept, local OCR (`rapidocr_onnxruntime`), and `/complaint/analyze` all work live. Deducted for unconfigured SMTP/WhatsApp/SMS and missing `faster_whisper` / `DEEPGRAM_API_KEY` for server STT. |
| Scalability and feasibility | 5 | **3** | Multi-service Dockerfiles and `docker-compose.prod.yml` exist; H2 dev database vs production MySQL/Mongo/Redis backup-restore not executed in this pass. |
| **Total** | **100** | **68 / 100** | **Honest, non-inflated score based solely on executed evidence.** |

---

## Judge Q&A (10 Required Answers)

1. **What problem does ARAM solve?** Helps citizens describe legal/civic grievances in their own language, triage urgency/safety, surface relevant helplines and statutory pointers, and track requests with volunteer guides.
2. **Who benefits?** Tamil Nadu citizens needing plain-language legal aid intake, law-college legal aid clinics, and volunteer guides managing intake queues.
3. **Why is AI genuinely necessary?** Multilingual intake, emergency crisis interception across Tamil/Tanglish/Hindi/Hinglish/English, OCR of uploaded documents, and case-to-guide matching reduce intake friction.
4. **What makes ARAM different from a normal chatbot?** Combines structured complaint submission, local ONNX OCR evidence extraction, deterministic crisis routing, role-based dashboards, support ticketing, and capability-gated volunteer matching.
5. **What works in the current implementation?** Spring Boot API (`67/67` JUnit pass), React frontend (`26/26` Vitest pass, build clean), local RapidOCR image extraction (`engine: rapidocr_onnxruntime`), safety/priority classification (`10/10` held-out emergency tests pass after fix), Elo matcher eligibility guards (`12/12` pass), contact form SQL persistence (`POST /api/support/contact` → `SUP-7C9D8449`).
6. **What is technically impressive?** Zero-key local image OCR via `rapidocr-onnxruntime`, multi-script emergency detection with curly-apostrophe & Devanagari support, fail-closed security (`INTERNAL_API_TOKEN` & `APP_ENCRYPTION_KEY` enforcement), honest `emailStatus: FAILED` tracking.
7. **What is weak or unnecessary?** No live SMTP/WhatsApp/SMS/Deepgram/Gemini/Bhashini keys configured; `/chat/ask` RAG lacks a minimum similarity/confidence threshold (returns 5 citations for fictional laws); 65 AI tests still hardcode the old removed token `aram-secret-token-2026`.
8. **What could cause hackathon rejection?** Claiming emails, WhatsApp, SMS, or cloud speech work live without credentials; claiming "government-approved" or "accredited" status; showing `/chat/ask` answering a fictional act with 5 citations; claiming Whisper is loaded (fixed in `speech_to_text.py` so `/health` now reports honestly).
9. **What can be demonstrated reliably?** Live `/` landing page & emergency helplines, `/login` validation, contact form persistence to Support Inbox, `/chatbot` emergency interception (e.g. Tele-MANAS `14416`), `/complaint/analyze` non-false-positive triage (`diesel/studies/skill/grape` → `MEDIUM`), local image OCR (`rapidocr_onnxruntime`), and the updated ARAM brand emblem.
10. **What claims must the presentation avoid?** Do NOT claim ARAM is government-operated, DLSA-accredited, an official complaint registry, sending live emails/WhatsApp/SMS (until credentials are set), providing certified legal advice, or running Whisper/Deepgram/Bhashini live in this local demo setup.
