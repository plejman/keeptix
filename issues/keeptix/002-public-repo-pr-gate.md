# #2 Publish public repo + pull-request security gate

Type: human-in-the-loop
Status: done 2026-12-20
Blocked by: #1
PRD: ../../docs/PRD.md

## What this delivers
The project lives in a public GitHub repo where no pull request can merge unless the security and quality checks pass.

## Scope
- **Human step:** Patryk confirms creating the public repo `keeptix` (outward-facing, hard to reverse).
- Push the walking skeleton; `LICENSE` (Apache 2.0), `README.md` (incl. note that ML Kit is a closed Google component), `SECURITY.md`.
- GitHub Actions PR workflow: build, unit tests, Android Lint, manifest permission test, CodeQL (Kotlin), Semgrep, gitleaks, OSV-Scanner.
- Dependabot (Gradle + GitHub Actions), secret scanning push protection, branch protection on `main` requiring all checks.
- Actions pinned by commit SHA; workflow `permissions:` least privilege.

## Definition of done
- A test PR with a deliberate leaked fake secret is blocked by gitleaks; a clean PR passes all checks.
- Branch protection verified: direct push to `main` rejected.
- All workflow files lint clean (actionlint).
