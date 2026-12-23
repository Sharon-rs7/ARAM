# ARAM — Current Test & Verification Report (23 December 2026)

Branch: `release/v1`

## Automated Test Suites

| Layer | Command | Result | Notes |
| :--- | :--- | :--- | :--- |
| **Java Backend** | `cd aram-backend && ./mvnw.cmd test` | **66 passed, 0 failed, 0 skipped** | Includes `ClaudeRemediationRegressionTest`, `GuideOnboardingE2ETest`, `Phase3SupportAndAclTest`, `SecurityAccessControlRegressionTest`, `ProductionSecurityGuardTest`, `EncryptionServiceTest`, `LegalGuidePerformanceServiceTest`, `ProfileCompletionServiceTest`, `FileUploadValidatorTest` |
| **Python AI & Safety** | `cd ai-service && pytest tests/ -q` | **316 passed, 0 failed** | Includes 203-case multilingual safety benchmark + `test_claude_remediation.py` |
| **Python Held-Out Crisis Set** | `cd ai-service && pytest tests/test_emergency_heldout.py -v` | **9 passed, 1 failed** | Honest miss: `"पति मुझे रोज मारता है"` (non-contiguous `"पति ... मारता है"`) |
| **Frontend Vitest** | `npx vitest run src/__tests__/SupportInbox.test.jsx --pool=forks` (and full 7-file suite `npx vitest run --maxWorkers=1`) | **25 passed (7 files) + 1 passed (`SupportInbox.test.jsx`)** | Verified `ProtectedRoute`, `Section12EligibilityModal`, `SupportInbox`, `SubmitComplaint`, `LoginRender`, `CivicFeatures`, `AiResultCard`, `common`, `complaintService` |
| **Frontend Production Build** | `npm run build` | **Passed** (`10.86s`) | Zero missing exports or bundle errors |
| **Secret Scan (Branch)** | `gitleaks detect --log-opts="origin/main..HEAD" --redact --verbose` | **0 leaks** (`8 commits scanned`) | Older public history had 11 findings (incl. `DEEPGRAM_API_KEY` in `571ee067` — rotate if active) |

## Blocked / Pending Live Checks
- **Live SMTP Email, Google OAuth, SMS, WhatsApp:** Blocked by missing live credentials in `.env`.
- **MySQL Backup & Restore Drill:** Blocked locally (`mysql`/`mysqldump` CLI not installed in PATH).
- **Multi-Role Browser E2E & Light/Dark Screenshots:** Pending live browser capture against running servers.
