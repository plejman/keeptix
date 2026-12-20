# #14 Release pipeline: signed, attested, scanned

Type: human-in-the-loop
Blocked by: #2
PRD: ../../docs/PRD.md

## What this delivers
Pushing a `v*` tag, after manual approval, produces a signed APK with a CycloneDX SBOM, a MobSF report and a build provenance attestation attached to the GitHub release.

## Scope
- **Human step:** Patryk generates the release keystore, stores the offline copy in Vaultwarden and adds keystore + passwords to GitHub Secrets of the protected `release` environment (required reviewer: Patryk).
- Release workflow on `v*` tags: build, sign, CycloneDX SBOM, dependency license check against an allow-list, MobSF static scan (fail on high findings), `actions/attest-build-provenance`.
- Release notes template (English).

## Definition of done
- A test tag produces a release with APK, SBOM, MobSF report and attestation; `gh attestation verify` succeeds on the APK.
- Release job cannot run without the manual approval.
- APK installs over a previous build on the Razr (same signature).
