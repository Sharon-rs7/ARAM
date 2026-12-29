# ARAM — Deployment Readiness & Security Checklist

**Updated:** 2026-12-28  
**Branch:** `feature/rbac-case-dispatch`  
**Automated Code / Build / Test Readiness:** **PASS** (Backend `68/68`, Frontend `26/26` + Vite build, AI `351/351`, Dev & Prod Compose valid, `dist/` secret scan clean)  
**Docker Live Rebuild Status:** **PENDING** (Docker Desktop daemon is not running in this session; launch Docker Desktop and run the commands in Section 4)  
**Production Deployment Verdict:** **READY FOR STAGING / PRE-PROD** (final public launch gated on Section 3 manual items)

---

## 1. Security & Hardening Checklist

| Check | Evidence | Status |
| :--- | :--- | :--- |
| Fail-closed `INTERNAL_API_TOKEN` (Python AI) | Startup fails when missing/weak (`ai-service/app/config.py`) | `VERIFIED PASS` |
| Fail-closed `APP_ENCRYPTION_KEY` (Java Backend) | Startup fails when missing/fallback (`EncryptionService.java`) | `VERIFIED PASS` |
| `ProductionSecurityGuard` & `.env.production` secrets | `JWT_SECRET`, `APP_ENCRYPTION_KEY`, `INTERNAL_API_TOKEN`==`AI_INTERNAL_TOKEN`, non-root `DB_USERNAME`, DB/Redis/Mongo passwords, Super Admin bootstrap, matching `GOOGLE_CLIENT_ID`==`VITE_GOOGLE_CLIENT_ID`, `APP_MAIL_ENABLED=true` all verified (`PASS`, no values printed) | `VERIFIED PASS` |
| WhatsApp & SMS sandbox silent-success guard | `SmsService.java` & `WhatsAppService.java` now return `false` in sandbox mode when `prod`/`production` profile is active (verified in `CommunicationIntegrationTest`) | `VERIFIED PASS` |
| `.env` / `.env.production` gitignored | Confirmed in `.gitignore` | `VERIFIED PASS` |
| Frontend bundle secret scan (`dist/`) | Scanned all JS/HTML/CSS assets — zero real secrets found (`sk-` hits verified as Tailwind `mask-*` classes and `task-${...}`) | `VERIFIED PASS` |
| Emergency helpline localization & invariant | EN/TA/HI/Tanglish crisis alerts, trafficking rule, housing negative guard, structural invariant preventing clarification-only reply when `emergency=true` | `VERIFIED PASS` |
| Legal source attribution & RAG integrity | 4-tier `SourceType` enum; removed hardcoded `KanoonGPT` / `statute` mislabeling from `chunk_documents.py` and `build_index.py`; zero-vector index-write guard active | `VERIFIED PASS` |
| Tanglish routing & clarification localization | Fixed `conversation_manager.py` concrete-fact bypass & `ta_tanglish` prompt, and `response_generator.py` `ta_tanglish` headings | `VERIFIED PASS` |
| `scripts/backup_database.ps1` hardening | Removed hardcoded path/credentials/port `8081`; repo-relative path, local/Docker `mysqldump`, env-driven REST snapshot (`8082`), safe `docker exec -e MYSQL_PWD` | `VERIFIED PASS` |
| Compose & Nginx production hardening | Removed obsolete `version: '3.8'`, added `VITE_*` build args, replaced unused `RAG_INDEX_PATH` with `VECTOR_STORE_PATH`, added `core-backend` & `frontend` healthchecks + `ai-service` `start_period: 120s`, added `120s` Nginx timeouts on `/api/` & `/ai-api/` | `VERIFIED PASS` |
| Rotate credentials previously shared in chat | Rotate Gmail App Password (`SPRING_MAIL_PASSWORD`) and Twilio Auth Token (`TWILIO_AUTH_TOKEN`) directly in their consoles if previously exposed | `ACTION REQUIRED` |
| Historical Gitleaks review | Audit older commits flagged in prior scan before public repo exposure | `NEEDS REVIEW` |
| Legal & DPDP privacy/retention review | Required before accepting real citizen data | `NEEDS HUMAN REVIEW` |

---

## 2. Verified Automated Checks (2026-12-28)

| Suite / Command | Result |
| :--- | :--- |
| `cd aram-backend && .\mvnw.cmd -B test` | **PASS** (`Tests run: 68, Failures: 0, Errors: 0, Skipped: 0`) |
| `npm run build` (Vite production build) | **PASS** (`built in 33.55s`) |
| `npx vitest run --pool=forks --maxWorkers=2` | **PASS** (`8/8` test files, `26/26` tests) |
| `.\ai-service\venv\Scripts\python.exe -m pytest ai-service/tests/ -q --no-header` | **PASS** (`351 passed, 6 warnings`) |
| `docker compose config --quiet` | **PASS** (exit `0`, zero warnings) |
| `docker compose -f docker-compose.prod.yml --env-file .env.production config --quiet` | **PASS** (exit `0`, zero warnings) |
| Tanglish clarification & heading verification | **PASS** (`ALL_TANGLISH_CHECKS_PASS`) |
| Frontend `dist/` secret scan | **PASS** (no secrets found) |

Non-blocking warnings noted:
- `google.generativeai` `FutureWarning` (migration to `google.genai` recommended for next release).
- FastAPI `@app.on_event` deprecation warnings (migration to `lifespan` handler recommended).
- Vite chunk size warning (>500 kB minified; code splitting optional).

---

## 3. Remaining Manual / Production Launch Gates

- [ ] **Start Docker Desktop** and rebuild/verify the updated containers (see Section 4).
- [ ] **Set `GEMINI_API_KEY`** in `.env.production` (or secret manager — server-side only, never `VITE_*`).
- [ ] **Set production HTTPS domain** in `.env.production` for `APP_FRONTEND_URL` and `APP_CORS_ALLOWED_ORIGINS` (currently `http://localhost` for local testing).
- [ ] **Configure live SMS** (`APP_SMS_PROVIDER=TWILIO` or `MSG91` with DLT template) and **WhatsApp Cloud API** (`WHATSAPP_ENABLED=true`) if live messaging is required; otherwise they fail closed (`false`) in `prod`.
- [ ] **Rebuild semantic RAG index** with real non-zero embeddings and verified official statutory corpus per [Verified Corpus Manifest](ARAM_VERIFIED_CORPUS_MANIFEST.md) (keep a backup of the existing `chatbot_retriever.pkl`).
- [ ] **Clean-volume prod MySQL test** verifying non-root `aram_user` startup + Flyway migrations + `scripts/backup_database.ps1` backup/restore drill.
- [ ] **Host sizing**: Provision **≥ 6–8 GiB RAM** for running MySQL, MongoDB, Redis, Spring Boot, Nginx, and FastAPI AI (OCR/Whisper/embeddings).
- [ ] **Human legal & DPDP review** before accepting live citizen data.
- [ ] **Live interactive OAuth test** (Google Sign-In click-through on production domain).

---

## 4. Next Commands Once Docker Desktop Is Running

```powershell
# 1. Verify Docker daemon is up (and ideally allocated 6-8 GiB RAM in Settings -> Resources)
docker info --format "ServerVersion={{.ServerVersion}} Mem={{.MemTotal}} CPUs={{.NCPU}}"

# 2. Rebuild ai-service (CPU-only PyTorch, no TensorFlow/Keras 3) and frontend/backend
docker compose -f docker-compose.prod.yml --env-file .env.production build --pull

# 3. Bring up the production stack and wait for healthchecks
docker compose -f docker-compose.prod.yml --env-file .env.production up -d
docker compose -f docker-compose.prod.yml --env-file .env.production ps

# 4. Verify live health endpoints (confirm embeddingModelState / retrievalMode)
curl.exe -s http://localhost:8000/health
curl.exe -s http://localhost:8082/actuator/health
curl.exe -s -o NUL -w "frontend=%{http_code}\n" http://localhost/

# 5. (Optional, after backing up) Test SentenceTransformer load & rebuild non-zero RAG index
Copy-Item ai-service\models\chatbot_retriever.pkl backups\chatbot_retriever.pkl.bak
docker exec -it aram-prod-ai python -m rag.ingestion.build_index

# 6. Run MySQL backup drill
.\scripts\backup_database.ps1 -DockerContainer aram-prod-mysql -DbUser aram_user
```

See also: [AI Trust & RAG Recovery](ARAM_AI_TRUST_AND_RAG_RECOVERY.md) · [Docker Health Report](ARAM_DOCKER_HEALTH_REPORT.md) · [Verified Corpus Manifest](ARAM_VERIFIED_CORPUS_MANIFEST.md)
