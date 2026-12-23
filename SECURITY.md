# Security Policy

## Reporting a Vulnerability

If you discover a security issue in ARAM, please do **not** open a public GitHub issue with exploit details or credentials. Report it privately via the repository maintainers or the configured `SUPPORT_EMAIL` channel.

## Security Model & Known Boundaries

- **Student / Experimental Project:** ARAM is a student-built legal information and grievance-guidance platform. It is **not** an official government portal and must not be deployed to real citizens without completing the deployment readiness checklist in [`docs/reports/DEPLOYMENT_CHECKLIST.md`](docs/reports/DEPLOYMENT_CHECKLIST.md).
- **Fail-Closed Secrets:** Production startup aborts if `JWT_SECRET`, `APP_ENCRYPTION_KEY`, or `INTERNAL_API_TOKEN` are missing or use development placeholders.
- **No Production Demo Seeding:** Demo accounts are never seeded unless `app.seed.enabled=true` is explicitly set in a non-production profile.
- **Encryption at Rest:** Sensitive complaint text, chat messages, guide notes, and OCR outputs are encrypted at rest using server-side AES-GCM-256 (`EncryptionService`). This is **not** end-to-end encryption.
- **Secret Scanning:** `.github/workflows/ci.yml` runs Gitleaks on pull requests and pushes to `main`/`develop` (see [`docs/reports/DEPLOYMENT_CHECKLIST.md`](docs/reports/DEPLOYMENT_CHECKLIST.md) for current scan results).
