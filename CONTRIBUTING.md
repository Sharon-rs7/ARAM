# Contributing to ARAM

Thank you for helping improve ARAM!

## Branching & Pull Requests

1. Branch from `main` (or the active release branch). Never push directly to `main`.
2. Keep pull requests focused and include regression tests for any bug fix or new rule.
3. All CI checks (Java JUnit, Python Pytest, Frontend Vitest + Vite build, and Gitleaks secret scan) must pass before merging.

## Running Tests Locally

### Java Backend (`aram-backend`)
```bash
cd aram-backend
./mvnw test
```

### Python AI Service (`ai-service`)
```bash
cd ai-service
pytest tests/ -q
```

### Frontend (`src`)
```bash
npm ci
npx vitest run
npm run build
```

### Secret Scan
```bash
gitleaks detect --log-opts="origin/main..HEAD" --redact --verbose
```
