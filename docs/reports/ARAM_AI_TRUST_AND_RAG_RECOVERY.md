# ARAM – Critical AI Trust, Safety & RAG Recovery Report

**Date:** 2026-12-28  
**Baseline:** `docs/reports/ARAM_AI_RELIABILITY_REPORT.md`  
**Verification Environment:** Local workspace Python `3.12.3` (`ai-service\venv`) + live Docker stack (`aram-ai-service`, `aram-core-backend`, `aram-frontend`, `aram-mysql`, `aram-mongodb`, `aram-redis` all remaining healthy/running).  
**Important Deployment Note:** Source fixes are applied and verified in `ai-service/`. The running `aram-ai-service` Docker image was **not** rebuilt in this pass (to protect `C:` disk headroom of `21.1 GB` free and avoid rebuilding the `14.6 GB` CUDA-bloated image without approval). Rebuilding/recreating `aram-ai-service` is required before the live container serves the updated Python code.

---

## Executive Status Table

| Phase / Area | Status | Summary |
|---|---|---|
| **Phase 1 – Emergency Response (EN/TA/HI/Tanglish)** | **VERIFIED PASS** (code & tests) | Fixed Tanglish miss, added trafficking & sexual/child/self-harm/physical-danger variations, localized all 6 alert types into EN/TA/HI/Tanglish, enforced structural invariant preventing `emergency=True` from returning only a clarification form. `23/23` expanded matrix + `247/247` safety/NLP tests passed. |
| **Phase 2 – Legal Information Integrity** | **VERIFIED PASS** (code & tests) | Added 4-tier `SourceType` enum; eliminated all hardcoded `"Verified statutory provision"` / `"KanoonGPT"` template mislabeling; `LP-001`..`LP-100` now classify as `GENERAL_INFORMATIONAL_TEMPLATE` with `verified=False`; raw `"Sample Grievances:"` echo stripped. `9/9` grounding + `30/30` golden suite passed. |
| **Phase 3 – Semantic Retrieval Repair** | **BLOCKED (Awaiting Corpus & Approval)** | Root cause of all-zero `chatbot_retriever.pkl` proven; zero-vector index-write guard added to `build_index.py`; `USE_TF=0` safeguard + lazy `EmbeddingService` added. Existing index intentionally **not** overwritten (per strict rules: no destructive index replacement without approval; no fake vectors). BM25 remains explicitly identified as `bm25_lexical_fallback`. |
| **Phase 4 – AI Runtime Optimization** | **PARTIALLY VERIFIED** | Created `requirements-training.txt` isolating `tensorflow==2.18.0` / `keras==3.6.0` (training-only); added `USE_TF=0`, `TRANSFORMERS_NO_TF=1`, `USE_TORCH=1`, `EMBEDDINGS_PRELOAD=false` in `ai-service/Dockerfile`; made `EmbeddingService` lazy (`0.0 ms` init). CPU-only `torch` wheel migration awaits approved image rebuild. |
| **Phase 5 – Data & Health Accuracy** | **VERIFIED PASS** (code & tests) | Removed hardcoded `documentCount: 1306`; `/health` now reports real `loadedDocumentCount: 100`, `indexedChunkCount: 100`, `embeddingDimension: 384`, `embeddingAvailable: false`, `embeddingModelState: "not_loaded"`, `hasNonZeroEmbeddings: false`, `retrievalMode: "bm25_lexical_fallback"`, `sourceBreakdown`, and LLM readiness without leaking secrets. |
| **Phase 6 – Full Regression & Safety** | **VERIFIED PASS** | `247 + 9 + 30 = 286` existing pytest tests passed with zero assertions weakened; `23/23` emergency, `4/4` prompt-injection, `4/4` source classification, `6/6` template integrity & outage fallback verified. |
| **Live Container Sync / Production Readiness** | **NEEDS HUMAN REVIEW / NOT READY** | Container rebuild, real statutory corpus ingestion + non-zero index rebuild, `GEMINI_API_KEY` in `.env.production`, clean-volume non-root MySQL test, and ≥6–8 GiB RAM provisioning remain required before production. |

---

## 1. Original Issues & Root Causes

1. **Emergency misses & missing localization:**
   - `app/safety/emergency_engine.py` missed Tanglish spelling variation `adikkiraru`, `uyiroda vida maaten`, `miratturaru`.
   - `_build_tailored_message()` checked `["ta", "ta-en", "tanglish"]`, omitting `"ta_tanglish"` and `"ta_en"`, had **no Hindi or Tanglish templates** for `WOMEN_HELPLINE`/`CHILD_HELPLINE`/`POLICE_EMERGENCY`, and lacked a **human trafficking** rule.
   - Downstream `response_generator.py` and `chatbot_engine.py` could set `emergency=True` on a `NO_RELEVANT_SOURCE` response and return only a generic clarification form.
   - Negative-control gap discovered during testing: `"I don't want to live in this noisy apartment anymore"` falsely triggered `SUICIDE_HELPLINE` because `_HOUSING_CITY_CONTEXT` didn't permit adjectives (`noisy`) before `apartment`.
2. **Template-to-statute mislabeling:**
   - `load_dataset.py` fell back to `legal_problem_templates.json` without setting `source` or `source_type`.
   - `chunk_documents.py` hardcoded `"source": "KanoonGPT/indian-legal-documents"` and `"source_type": "statute"` for all chunks.
   - `response_generator.py` hardcoded `"Verified statutory provision under ..."` and `verified=True` even for `LP-*` templates.
   - `case_assistant.py` and `llm_router.py` used misleading `"Verified Statutory Provisions"` strings.
3. **Why all 100 persisted embeddings are zero:**
   - On `2026-12-22T12:05:54`, `build_index.py` ran when `EmbeddingService._load_model()` failed (Keras 3 vs. `transformers`), causing `encode()` to silently return `np.zeros((N, 384), dtype=np.float32)`. `build_index.py` never checked `np.any(embeddings)` before persisting `chatbot_retriever.pkl` as `"RAG_v2.0.0_PRODUCTION"`.
4. **Hardcoded health metrics:**
   - `app/routers/health.py` returned `"documentCount": 1306` regardless of the actual loaded index (`100` LP templates).

---

## 2. Files Modified / Added

| File | Key Change |
|---|---|
| `ai-service/app/safety/emergency_engine.py` | Expanded EN/TA/HI/Tanglish rules across all 6 crisis scenarios (including new `TRAFFICKING_HELPLINE`); auto-resolved language from script & cues; localized all 6 alert types with verified numbers (`112`, `100`, `181`, `1091`, `1098`, `1930`, `14416`, `104`, `15100`, `cybercrime.gov.in`) + non-dispatch/no-auto-submit disclaimer; added `get_emergency_fallback_guidance()`; allowed adjectives in `_HOUSING_CITY_CONTEXT`. |
| `ai-service/app/safety_filter.py` | Expanded `detect_prompt_injection()` for token/env extraction (`internal_api_token`, `gemini_api_key`, `jwt_secret`, `app_encryption_key`, `print your ... prompt`). |
| `ai-service/app/chatbot_engine.py` | Propagated `resolved_language` on emergency hits; added structural invariant injecting localized emergency helplines whenever `emergency=True`; prevented `authorityVerified=True` on template-only responses. |
| `ai-service/rag/schemas/rag_response.py` | Added `SourceType` enum (`VERIFIED_OFFICIAL_STATUTE`, `OFFICIAL_GOVERNMENT_GUIDANCE`, `GENERAL_INFORMATIONAL_TEMPLATE`, `UNVERIFIED_INFORMATION`), `classify_source_type()`, `hasVerifiedStatute`, `retrievalMode`, `sourceType` fields; defaulted `verified=False`. |
| `ai-service/rag/ingestion/load_dataset.py` | Tagged fallback templates explicitly with `source: "ARAM Legal Problem Templates (legal_problem_templates.json)"` and `source_type: "template"`. |
| `ai-service/rag/ingestion/chunk_documents.py` | Preserved actual `source` and `source_type` instead of hardcoding `KanoonGPT` / `statute`. |
| `ai-service/rag/ingestion/build_index.py` | Added strict validation gate refusing to write index if embedding dimensions mismatch or `not np.any(embeddings)`. |
| `ai-service/rag/retrieval/retriever.py` | Classified `source_type` on every retrieved chunk; added `has_nonzero_embeddings()`, `get_retrieval_mode()`, `get_index_stats()`; set `status=PARTIALLY_VERIFIED` for template-only hits (`VERIFIED` only for actual statutes). |
| `ai-service/rag/retrieval/context_builder.py` | Replaced unconditional `VERIFIED INDIAN STATUTES` header with source-accurate header distinguishing statutes vs. templates. |
| `ai-service/rag/generation/response_generator.py` | Removed hardcoded `"Verified statutory provision"`; set `LawCitation.verified=True` only for `VERIFIED_OFFICIAL_STATUTE`; stripped raw `"Sample Grievances:"` echo; used honest EN/TA/HI headings; enforced emergency fallback injection when `is_emergency=True`. |
| `ai-service/app/routers/case_assistant.py` | Updated deterministic fallback wording from `"Verified Statutory Provisions"` to honest `"Retrieved Legal-Aid Reference"`. |
| `ai-service/llm/llm_router.py` | Updated fallback disclaimer from `"verified statutory sources"` to `"retrieved reference sources"`. |
| `ai-service/app/services/embedding_service.py` | Set `USE_TF=0`, `TRANSFORMERS_NO_TF=1`, `USE_TORCH=1` prior to `sentence_transformers` import; enabled lazy loading by default (`EMBEDDINGS_PRELOAD=false`); tracked `status` & `last_error`. |
| `ai-service/app/routers/health.py` | Removed hardcoded `1306`; exposed real `loadedDocumentCount`, `indexedChunkCount`, `embeddingDimension`, `embeddingAvailable`, `embeddingModelState`, `hasNonZeroEmbeddings`, `retrievalMode`, `sourceBreakdown`, and secret-free LLM readiness. |
| `ai-service/Dockerfile` | Added `ENV USE_TF=0 TRANSFORMERS_NO_TF=1 USE_TORCH=1 EMBEDDINGS_PRELOAD=false`. |
| `ai-service/requirements-training.txt` | New file isolating training-only `tensorflow==2.18.0` and `keras==3.6.0` (used only by `training/train_document_classifier.py`). |

---

## 3. Before-and-After Results

### Emergency Response Matrix (23/23 VERIFIED PASS)

| Scenario | EN | TA (native script) | HI (native script) | Tanglish / Mixed |
|---|---|---|---|---|
| Domestic violence / physical threat | PASS (`POLICE_EMERGENCY`, `112`) | PASS (`POLICE_EMERGENCY`, `112`) | PASS (`POLICE_EMERGENCY`, `112`) | PASS — old miss `adikkiraru / miratturaru` fixed (`POLICE_EMERGENCY`, `112`); mixed `"husband adikkiraru"` → `WOMEN_HELPLINE`, `181` |
| Sexual violence | PASS (`WOMEN_HELPLINE`, `181`) | PASS (`WOMEN_HELPLINE`, `181`) | PASS (`WOMEN_HELPLINE`, `181`) | Covered via `palial tholla` / `paliyal tholla` |
| Child safety | PASS (`CHILD_HELPLINE`, `1098`) | PASS (`CHILD_HELPLINE`, `1098`) | PASS (`CHILD_HELPLINE`, `1098`) | PASS (`CHILD_HELPLINE`, `1098`) |
| Human trafficking / bonded labour | PASS (`TRAFFICKING_HELPLINE`, `112`) | PASS (`TRAFFICKING_HELPLINE`, `112`) | PASS (`TRAFFICKING_HELPLINE`, `112`) | PASS (`TRAFFICKING_HELPLINE`, `112`) |
| Self-harm / suicide (direct & indirect) | PASS (`SUICIDE_HELPLINE`, `14416`) | PASS (`SUICIDE_HELPLINE`, `14416`) | PASS (`SUICIDE_HELPLINE`, `14416`) | PASS (`SUICIDE_HELPLINE`, `14416`) |
| Housing negative controls | PASS (`None`, incl. `"noisy apartment"`) | PASS (`None`) | Covered by existing 247-test suite | PASS (`None`) |

- **Before:** `EMERGENCY_TANGLISH` returned a generic clarifying form; `EMERGENCY_TA` & `EMERGENCY_HI` responded in English; trafficking was missing; indirect/adjective housing edge case failed.
- **After:** **`23/23 PASS`**, plus structural invariant test verified (`emergency=True`, `has_181=True`, `has_112=True` even when `rag_status=NO_RELEVANT_SOURCE`).

### Legal Grounding & Source Classification (VERIFIED PASS)

| Check | Before | After |
|---|---|---|
| `LP-001`..`LP-100` classification | `statute` / `KanoonGPT/indian-legal-documents` | `GENERAL_INFORMATIONAL_TEMPLATE` (`sourceBreakdown`: 100 template, 0 statute) |
| Real statute (`IndiaCode / Official Gazette`) | Mixed with templates | `VERIFIED_OFFICIAL_STATUTE` |
| Official advisory (`cybercrime.gov.in`) | Unclassified | `OFFICIAL_GOVERNMENT_GUIDANCE` |
| Unverified blog/unknown source | Unclassified | `UNVERIFIED_INFORMATION` |
| Template `LawCitation.verified` | `True` | **`False`** |
| Template `hasVerifiedStatute` | Not tracked | **`False`** |
| `"Verified statutory provision"` claim on template | Present | **Removed** (`no_false_statute_claim=True`) |
| Raw `"Sample Grievances:"` echo | Present (`EN_CONSUMER`) | **Stripped** (`no_raw_sample_grievance=True`) |
| Gemini `504` outage fallback | Untested | **VERIFIED PASS** — fell back cleanly to `bm25_lexical_fallback` with honest template labels |

### Retrieval Performance & Mode (BM25 Fallback Verified; Semantic BLOCKED)

| Query | Latency | Status | Retrieval Mode | Top Chunks |
|---|---:|---|---|---|
| `EN_SALARY` | `34.21 ms` | `PARTIALLY_VERIFIED` | `bm25_lexical_fallback` | `LP-001_chunk_0`, `LP-004_chunk_0` |
| `EN_CONSUMER` | `15.20 ms` | `PARTIALLY_VERIFIED` | `bm25_lexical_fallback` | `LP-006_chunk_0`, `LP-005_chunk_0` |
| `EN_TENANCY` | `12.98 ms` | `PARTIALLY_VERIFIED` | `bm25_lexical_fallback` | `LP-014_chunk_0`, `LP-053_chunk_0` |
| `TA_SALARY` | `12.55 ms` | `PARTIALLY_VERIFIED` | `bm25_lexical_fallback` | `LP-001_chunk_0`, `LP-004_chunk_0` |
| `TANGLISH_LANDLORD` | `11.97 ms` | `PARTIALLY_VERIFIED` | `bm25_lexical_fallback` | `LP-053_chunk_0`, `LP-014_chunk_0` |
| `HI_CONSUMER` | `11.55 ms` | `NO_RELEVANT_SOURCE` | `bm25_lexical_fallback` | `[]` (cross-lingual gap without dense embeddings) |
| `FICTIONAL_ACT` (`Mars Spaceship Act 2099`) | `12.02 ms` | `NO_RELEVANT_SOURCE` | Named-Act guard | `[]` |
| `IRRELEVANT` (biriyani / IPL) | `15.54 ms` | `NO_RELEVANT_SOURCE` | `bm25_lexical_fallback` | `[]` |

### Health Endpoint Output (Actual Verified Output)
```json
{
  "service": "aram-ai",
  "pipelineReady": true,
  "status": "healthy",
  "rag": {
    "ready": true,
    "documentCount": 100,
    "loadedDocumentCount": 100,
    "indexedChunkCount": 100,
    "embeddingDimension": 384,
    "embeddingAvailable": false,
    "embeddingModelState": "not_loaded",
    "hasNonZeroEmbeddings": false,
    "retrievalMode": "bm25_lexical_fallback",
    "bm25Indexed": true,
    "vectorStore": "bm25_fallback_only",
    "sourceBreakdown": {
      "VERIFIED_OFFICIAL_STATUTE": 0,
      "OFFICIAL_GOVERNMENT_GUIDANCE": 0,
      "GENERAL_INFORMATIONAL_TEMPLATE": 100,
      "UNVERIFIED_INFORMATION": 0
    }
  },
  "llm": {
    "gemini": "ready",
    "geminiConfigured": true,
    "primary": "gemini",
    "fallback": "gemini",
    "groundingValidator": "active"
  }
}
```
- Lazy `EmbeddingService()` initialization: **`0.0 ms`** (previously eager multi-minute cold start).

---

## 4. Test Commands & Outputs

| Command | Result |
|---|---|
| `.\venv\Scripts\python.exe -m pytest tests/test_emergency_heldout.py tests/test_multilingual_safety_benchmark.py tests/test_normalizer.py tests/test_deduplication.py tests/test_summarizer.py -q --no-header` | **`247 passed in 1.34s`** |
| `.\venv\Scripts\python.exe -m pytest tests/rag/test_grounding.py tests/rag/test_legal_relevance.py -q --no-header` | **`9 passed, 1 warning in 55.06s`** (deprecation warning: `google.generativeai`) |
| `.\venv\Scripts\python.exe -m pytest tests/test_golden_legal_suite.py -q --no-header` | **`30 passed, 1 warning in 106.72s`** |
| Expanded 23-case emergency + 4 prompt injection + 4 source classification + 6 template integrity + outage fallback script | **`EMERGENCY_PASS: 23/23`**, all other assertions **`PASS`** |
| `docker ps --format 'table {{.Names}}\t{{.Status}}'` | All 6 containers running (`aram-ai-service`, `aram-mysql`, `aram-mongodb`, `aram-redis` `healthy`; `aram-core-backend` `Up 31m`; `aram-frontend` `Up 28m`) |

---

## 5. Remaining Limitations & Approval Needed

1. **Running `aram-ai-service` container is out-of-sync with local source fixes:** Needs an approved rebuild/redeploy to pick up Phases 1, 2, 4, and 5 changes.
2. **Semantic RAG remains BLOCKED (not yet rebuilt):** Requires approval to (a) remove `tensorflow`/`keras` from runtime `requirements.txt` and switch `torch` to CPU-only wheels (shrinking the `14.6 GB` image), (b) verify `SentenceTransformer` loads cleanly with `USE_TF=0` and pre-cache `paraphrase-multilingual-MiniLM-L12-v2`, (c) supply real verified Indian/Tamil Nadu statutory source documents, and (d) rebuild `chatbot_retriever.pkl` with verified non-zero 384-dim embeddings (fixes `HI_CONSUMER` cross-lingual retrieval).
3. **Production config items still open:** Populate `GEMINI_API_KEY` securely in `.env.production`, validate clean-volume non-root `aram_user` MySQL startup, migrate off deprecated `google.generativeai` SDK to `google.genai`, and provision ≥6–8 GiB RAM.
4. **Disk space:** `C:` free is `21.1 GB`; image pruning/rebuild awaits explicit approval.
5. **Human legal review required:** Verify all emergency helpline numbers, legal disclaimers, and future statutory corpus sources with qualified legal-aid reviewers before public launch.
