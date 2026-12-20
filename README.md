# Keeptix

An Android wallet for tickets and reservations that keeps everything **on the device**, encrypted, with **no `INTERNET` permission**. See [docs/PRD.md](docs/PRD.md).

## Build and verify

Requirements: Android SDK (platform 35) in `local.properties` (`sdk.dir=…`). Gradle provisions its own JDK 17 (`gradle/gradle-daemon-jvm.properties`), so the host JDK does not matter.

| Command | What it proves |
| --- | --- |
| `./gradlew ci` | Debug + release build, JVM unit tests, Android Lint, merged-manifest policy, license headers |
| `./gradlew connectedDebugAndroidTest` | `Vault` on a real device: round-trip, reopen, delete, DB unreadable without the key, no plaintext on disk |

Security checks wired into `check`:

- `verify<Variant>ManifestPolicy`: every permission in the **merged** manifest must be on an allow-list (`INTERNET` always fails); `allowBackup=false`; data-extraction rules exclude every domain.
- `verifyLicenseHeaders`: every Kotlin source and build script carries the Apache 2.0 header.

## License

Apache License 2.0, see [LICENSE](LICENSE).
