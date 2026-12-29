# ARAM – Proposed Verified Legal Corpus Manifest & Coverage Report (Stage 2)

**Status:** **PROPOSED – AWAITING APPROVAL BEFORE INGESTION**  
**Prepared Date:** `2026-12-28`  
**Current Index Status:** `ai-service/models/chatbot_retriever.pkl` (`100` English LP templates, `100 x 384` **all-zero** embeddings) — **NOT overwritten**.  
**Rule:** No random/unverified scraping. Every statutory item below must be downloaded from its official publisher PDF/HTML, SHA-256 hashed, parsed into `VERIFIED_OFFICIAL_STATUTE` / `OFFICIAL_GOVERNMENT_GUIDANCE` chunks with `section` provenance, embedded with non-zero vectors, and validated before replacing the existing index (with backup kept).

---

## 1. Statutory Documents (`VERIFIED_OFFICIAL_STATUTE`)

| # | Document Name | Official Source URL | Issuing Authority | Jurisdiction | Publication / Revision | Retrieval Date | Document Version | Verification Status |
|---:|---|---|---|---|---|---|---|---|
| 1 | **Bharatiya Nyaya Sanhita, 2023** (Act No. 45 of 2023) | `https://www.indiacode.nic.in/` (India Code handle pending exact bare-act PDF capture) | Parliament of India / Ministry of Law & Justice | Central (India) | Enacted 2023; commenced `2024-07-01` | Pending | Act 45 of 2023 | **NEEDS DOWNLOAD & HANDLE PIN** (replaces IPC 1860) |
| 2 | **Consumer Protection Act, 2019** (Act No. 35 of 2019) | `https://www.indiacode.nic.in/` (handle pending exact PDF capture) | Parliament of India | Central (India) | Enacted 2019 | Pending | Act 35 of 2019 | **NEEDS DOWNLOAD & HANDLE PIN** (replaces 1986 Act) |
| 3 | **Protection of Women from Domestic Violence Act, 2005** (Act No. 43 of 2005) | `https://www.indiacode.nic.in/` (handle pending exact PDF capture) | Parliament of India | Central (India) | Enacted 2005 | Pending | Act 43 of 2005 | **NEEDS DOWNLOAD & HANDLE PIN** |
| 4 | **Protection of Children from Sexual Offences (POCSO) Act, 2012** (Act No. 32 of 2012) | `https://www.indiacode.nic.in/handle/123456789/2079` | Parliament of India | Central (India) | Enacted 2012 (verify 2019 amendment consolidated PDF) | Pending | Act 32 of 2012 (as amended) | **URL VERIFIED – NEEDS PDF CAPTURE** |
| 5 | **Information Technology Act, 2000** (Act No. 21 of 2000) | `https://www.indiacode.nic.in/handle/123456789/1999` | Parliament of India | Central (India) | Enacted 2000 (verify 2008 amendment consolidated PDF) | Pending | Act 21 of 2000 (as amended) | **URL VERIFIED – NEEDS PDF CAPTURE** |
| 6 | **Right to Information Act, 2005** (Act No. 22 of 2005) | `https://www.indiacode.nic.in/` (handle pending exact PDF capture) | Parliament of India | Central (India) | Enacted 2005 | Pending | Act 22 of 2005 | **NEEDS DOWNLOAD & HANDLE PIN** |
| 7 | **Legal Services Authorities Act, 1987** (Act No. 39 of 1987) | `https://www.indiacode.nic.in/` (handle pending exact PDF capture) | Parliament of India | Central (India) | Enacted 1987 (verify amendments) | Pending | Act 39 of 1987 | **NEEDS DOWNLOAD & HANDLE PIN** |
| 8 | **Maintenance and Welfare of Parents and Senior Citizens Act, 2007** (Act No. 56 of 2007) | `https://www.indiacode.nic.in/` (handle pending exact PDF capture) | Parliament of India | Central (India) | Enacted 2007 | Pending | Act 56 of 2007 | **NEEDS DOWNLOAD & HANDLE PIN** |
| 9 | **The Code on Wages, 2019** (Act No. 29 of 2019) | `https://www.indiacode.nic.in/handle/123456789/13572` | Parliament of India | Central (India) | Enacted 2019 (**verify Gazette commencement status**) | Pending | Act 29 of 2019 | **URL VERIFIED – NEEDS COMMENCEMENT CHECK** |
| 10 | **Payment of Wages Act, 1936** (Act No. 4 of 1936) | `https://www.indiacode.nic.in/handle/123456789/1590` | Parliament of India | Central (India) | Enacted 1936 (transitional / subsumed by Code on Wages, 2019) | Pending | Act 4 of 1936 | **FLAGGED: TRANSITIONAL – CHECK OVERLAP** |
| 11 | **Tamil Nadu Regulation of Rights and Responsibilities of Landlords and Tenants Act, 2017** (Act No. 42 of 2017) | `https://www.indiacode.nic.in/` (State Act handle pending capture) | Tamil Nadu Legislature | State (Tamil Nadu) | Enacted 2017 (verify TN amendments) | Pending | TN Act 42 of 2017 | **NEEDS DOWNLOAD & HANDLE PIN** (replaces TN 1960 Act) |

---

## 2. Official Government Guidance & Grievance Portals (`OFFICIAL_GOVERNMENT_GUIDANCE`)

| # | Resource Name | Official Source URL | Issuing Authority | Jurisdiction | Publication / Revision | Retrieval Date | Document Version | Verification Status |
|---:|---|---|---|---|---|---|---|---|
| 1 | **NALSA Legal Aid & Helpline (15100)** | `https://nalsa.gov.in/` | National Legal Services Authority (NALSA) | Central (India) | Live portal | `2026-12-28` (verified via search) | Live | **VERIFIED** (15100 toll-free) |
| 2 | **TNSLSA Legal Services & Helpline (1800 4252 441)** | `https://tnslsa.tn.gov.in/` | Tamil Nadu State Legal Services Authority | State (Tamil Nadu) | Live portal | `2026-12-28` (verified via search) | Live | **VERIFIED** (`1800 4252 441`, 10 AM–6 PM working days) |
| 3 | **National Cyber Crime Reporting Portal (1930)** | `https://cybercrime.gov.in/` | Ministry of Home Affairs (I4C) | Central (India) | Live portal | `2026-12-28` (verified via search) | Live | **VERIFIED** (`1930` 24x7) |
| 4 | **National Consumer Helpline (1915 / 1800-11-4000)** | `https://consumerhelpline.gov.in/` | Dept. of Consumer Affairs, GoI | Central (India) | Live portal | `2026-12-28` (verified via search) | Live | **VERIFIED** (`1915`, SMS/WA `8800001915`, 8 AM–8 PM) |
| 5 | **e-Jagriti Consumer Dispute E-Filing** | `https://e-jagriti.gov.in/` | Dept. of Consumer Affairs, GoI | Central (India) | Live portal (integrates/succeeds `edaakhil.nic.in`) | `2026-12-28` (verified via search) | Live | **VERIFIED** (preferred over legacy `edaakhil.nic.in`) |
| 6 | **Tele-MANAS Mental Health Helpline (14416 / 1800-891-4416)** | `https://telemanas.mohfw.gov.in/` | Ministry of Health & Family Welfare, GoI | Central (India) | Live portal | `2026-12-28` (verified via search) | Live | **VERIFIED** (`14416` / `1800-891-4416` 24x7) |
| 7 | **CPGRAMS Public Grievance Portal** | `https://pgportal.gov.in/` | DARPG, GoI | Central (India) | Live portal | `2026-12-28` (verified via search) | Live | **VERIFIED** |
| 8 | **Tamil Nadu CM Helpline (Mudhalvarin Mugavari, 1100)** | `https://cmhelpline.tnega.org/` | Government of Tamil Nadu (TNeGA) | State (Tamil Nadu) | Live portal | `2026-12-28` (verified via search) | Live | **VERIFIED** (`1100`) |

---

## 3. Existing General Informational Templates (`GENERAL_INFORMATIONAL_TEMPLATE`)

| # | Dataset File | Source Classification | Language | Chunk Count | Status |
|---:|---|---|---|---:|---|
| 1 | `ai-service/datasets/legal_problem_templates.json` (`LP-001`..`LP-100`) | `GENERAL_INFORMATIONAL_TEMPLATE` | `en` | `100` | **KEEP SEPARATE** — never classify as verified statute; keep as fallback workflow/document checklist templates only. |

---

## 4. Flagged: Outdated / Superseded / Duplicate / Unavailable Items

| Item | Flag | Reason & Action |
|---|---|---|
| **Indian Penal Code (IPC), 1860** | **OUTDATED / SUPERSEDED** | Replaced by Bharatiya Nyaya Sanhita (BNS), 2023 (eff. `2024-07-01`). Retain historical mapping only for pre-July 2024 offences if needed; do not cite as active law for new incidents. |
| **Consumer Protection Act, 1986** | **OUTDATED / SUPERSEDED** | Replaced by Consumer Protection Act, 2019. Exclude from primary corpus. |
| **Tamil Nadu Buildings (Lease and Rent Control) Act, 1960** | **OUTDATED / SUPERSEDED** | Replaced by TN Regulation of Rights and Responsibilities of Landlords and Tenants Act, 2017. |
| **`edaakhil.nic.in`** | **DUPLICATE / LEGACY** | Integrated/succeeded by `e-jagriti.gov.in`. Point citizens to `e-jagriti.gov.in` as primary. |
| **Payment of Wages Act, 1936 vs. Code on Wages, 2019** | **OVERLAP – VERIFY COMMENCEMENT** | Confirm Gazette notification effective date for Code on Wages, 2019 before removing/marking 1936 Act superseded. |
| **`KanoonGPT/indian-legal-documents` (HuggingFace)** | **UNAVAILABLE / UNVERIFIED PROVENANCE** | Not present locally in repo or container; third-party mirror, not an official Gazette source. Do **not** cite as official statute without cross-checking India Code. |
| **Tamil & Hindi official statutory texts** | **GAP / UNAVAILABLE** | All 100 current templates are English-only (`{'en': 100}`). Official Tamil/Hindi translations (e.g., TN Legislative Dept. / Official Languages Wing) should be sourced separately or bridged via genuine multilingual dense embeddings. |

---

## 5. Corpus Coverage Report (Planned vs. Current)

| ARAM Domain | Current Index | Planned Official Statutory Coverage | Planned Official Guidance |
|---|---|---|---|
| **Criminal / Emergency** | Template only (`LP-*`) | BNS 2023 | `112` / `100`, TNSLSA/NALSA |
| **Domestic Violence / Women Safety** | Template only | PWDVA 2005, BNS 2023 | `181` / `1091`, DLSA |
| **Child Safety** | Template only | POCSO Act 2012 | `1098`, CWC / DLSA |
| **Cyber Fraud / IT** | Template only | IT Act 2000 | `cybercrime.gov.in` (`1930`) |
| **Consumer Disputes** | Template only | Consumer Protection Act 2019 | `consumerhelpline.gov.in` (`1915`), `e-jagriti.gov.in` |
| **Labour / Unpaid Wages** | Template only | Code on Wages 2019 / Payment of Wages Act 1936 | Labour Dept. / DLSA |
| **Tenancy (Tamil Nadu)** | Template only | TN Landlords & Tenants Act 2017 | Rent Authority / Rent Court |
| **Senior Citizens** | Template only | Senior Citizens Act 2007 | Maintenance Tribunal / `15100` |
| **RTI / Administrative** | Template only | RTI Act 2005 | `pgportal.gov.in`, `cmhelpline.tnega.org` (`1100`) |
| **Legal Aid Eligibility** | Template only | Legal Services Authorities Act 1987 | `nalsa.gov.in` (`15100`), `tnslsa.tn.gov.in` (`1800 4252 441`) |

**Approval Gate:** Confirm this source list (and whether you want official PDFs downloaded locally into `ai-service/data/official_corpus/` plus whether to pre-cache `paraphrase-multilingual-MiniLM-L12-v2`) before Stage 3 ingestion & index rebuild begins.
