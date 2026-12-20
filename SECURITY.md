# Security policy

## Reporting a vulnerability

Please report vulnerabilities privately through GitHub's **Report a vulnerability** button (Security tab → Advisories). Do not open a public issue. Expect an answer within 7 days.

## Scope and posture

Keeptix is a personal, sideloaded app. Its security claims:

- **No network access.** The merged manifest contains no `INTERNET` permission; the build fails if any permission outside an allow-list appears (`verify<Variant>ManifestPolicy`).
- **Encrypted at rest.** All data lives in a SQLCipher database. Its key is random, generated on the device and stored only wrapped by an Android Keystore key. An instrumented test proves the database file cannot be opened without the key and holds no plaintext payload.
- **No Android backup or device transfer.** `allowBackup=false` and data-extraction rules exclude every domain (checked in the build).
- **Screens with codes block screenshots** (`FLAG_SECURE`).

Every pull request must pass: build, unit tests, Android Lint, manifest policy, CodeQL, Semgrep, gitleaks, OSV-Scanner and actionlint.

Not in scope: rooted devices (warning only), obfuscation and anti-tampering (MASVS-R), and the authenticity of imported `.pkpass` files (signatures are not verified).
