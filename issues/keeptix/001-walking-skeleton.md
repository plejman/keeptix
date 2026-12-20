# #1 Walking skeleton: manual reservation → encrypted vault → code screen

Type: AFK
Status: done 2026-12-20 (local, not yet pushed)
Blocked by: none
PRD: ../../docs/PRD.md

## What this delivers
A buildable app where a reservation with one code can be added by hand, is stored encrypted, appears in a list and is shown as a crisp, scannable code. The "no network" property is proven by a test from day one.

## Scope
- Gradle project: Kotlin, Jetpack Compose, minSdk 31, single module, package `dev.plejman.keeptix`, Apache 2.0 header policy.
- `Vault`: Room + SQLCipher; database key generated once, wrapped by an Android Keystore key that is **not** bound to biometric enrolment. Minimal schema: reservation (title, start, end, venue, booking number) with one code (payload, format, label).
- Manual entry form (PRD story 7) → saved via `Vault`.
- Upcoming list screen.
- Code screen via `CodeRenderer` (ZXing regeneration for QR, Aztec, PDF417, Code128, EAN): max brightness, keep screen on, `FLAG_SECURE` (stories 13, 16, 17).
- Manifest: no `INTERNET`, `allowBackup=false`, data-extraction rules exclude everything.
- Local CI script (Gradle task) that is green: build, unit tests, Android Lint.

## Definition of done
- Unit tests: `Vault` save/read/delete round-trip; DB file cannot be opened without the key.
- `CodeRenderer` round-trip test: render → decode equals payload for each supported format.
- Test on the **merged** manifest fails if any permission outside an allow-list appears (`INTERNET` explicitly).
- Test asserting `allowBackup=false` and the data-extraction rules.
- `./gradlew check` passes locally; app installs and shows a manually entered QR code on a device.
