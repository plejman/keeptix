# Keeptix

An Android wallet for tickets and reservations that keeps everything **on the device**, encrypted, with **no `INTERNET` permission**. See [docs/PRD.md](docs/PRD.md).

## Build and verify

Requirements: Android SDK (platform 37.1) in `local.properties` (`sdk.dir=…`). Gradle provisions its own JDK 17 (`gradle/gradle-daemon-jvm.properties`), so the host JDK does not matter.

| Command | What it proves |
| --- | --- |
| `./gradlew ci` | Debug + release build, JVM unit tests, Android Lint, merged-manifest policy, license headers |
| `./gradlew connectedDebugAndroidTest` | `Vault` on a real device: round-trip, reopen, delete, DB unreadable without the key, no plaintext on disk |

Security checks wired into `check`:

- `verify<Variant>ManifestPolicy`: every permission in the **merged** manifest must be on an allow-list (`INTERNET` always fails); `allowBackup=false`; data-extraction rules exclude every domain.
- `verifyLicenseHeaders`: every Kotlin source and build script carries the Apache 2.0 header.

Every pull request also runs CodeQL, Semgrep, gitleaks, OSV-Scanner (against `app/gradle.lockfile`) and actionlint; see [SECURITY.md](SECURITY.md).

## License

Apache License 2.0, see [LICENSE](LICENSE).

Planned on-device extraction uses Google ML Kit (bundled models), a closed-source component under Google's own terms; it is not covered by this project's license.
