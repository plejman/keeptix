# Keeptix — PRD

Status: draft, derived from the design (grilling) session of 2026-12-20. All decisions below are settled; reopen only with a reason.

## Problem Statement

Tickets and reservations (cinema, trains, flights, events, restaurants) arrive scattered across email attachments, screenshots and third-party apps. At the gate or till, finding the right code takes too long, often without network coverage. Existing wallets (Google Wallet) only accept passes issued by partners, and generic solutions either sync personal data to a cloud or read the whole mailbox.

Keeptix is also a **public DevSecOps portfolio project**: it must demonstrate a verifiable security posture (threat model, standards mapping, a CI pipeline that proves each control), not just claim one.

## Solution

An Android app that stores tickets and reservations **only on the device**, encrypted, and has **no `INTERNET` permission at all**. Items enter only through the Android share sheet (PDF, images, plain text, `.pkpass`). The app extracts codes and details on-device (ML Kit, bundled models), lets the user review and save, then shows a crisp, regenerated code at full brightness when needed. A Quick Settings tile, biometric unlock and a pre-event notification get the user from pocket to scannable code in two gestures. Calendar events are created with minimal data and can open the app directly. A retention policy removes sensitive material after events; backups are manual, passphrase-encrypted exports.

Users: the owner and family, installed by sideload. Public repo on GitHub under Apache 2.0. UI in English only.

## User Stories

### Ingest
1. As a user, I want to share a PDF ticket from my mail app to Keeptix, so that it is stored without the app reading my mailbox.
2. As a user, I want to share a screenshot of a ticket, so that tickets from apps without export can be saved.
3. As a user, I want to share selected email text (e.g. a booking confirmation), so that reservations without a code (restaurant, hotel) are stored too.
4. As a user, I want to share a `.pkpass` file, so that the code, title, date and venue are imported exactly, without OCR.
5. As a user, I want a "review & save" screen with extracted fields prefilled, so that I can fix OCR mistakes before saving.
6. As a user, I want uncertain fields (e.g. an ambiguous date like `03/04/2026`) highlighted, so that I know what to check.
7. As a user, I want to create a reservation manually, so that I can store something extraction could not read.
8. As a user, I want to be told when I share a ticket that is already stored (same code), so that I don't get duplicates; I can merge or keep both.
9. As a user, I want sharing a new document with the same booking number to offer "update existing", so that a rebooked flight replaces the old details.

### Reservations and codes
10. As a user, I want one reservation to hold several codes (e.g. 4 cinema seats, 2 flight legs), so that the list stays short.
11. As a user, I want each code to have a label (seat, leg, passenger), so that I show the right one.
12. As a user, I want to swipe between codes of one reservation (1/4, 2/4…), so that I can scan a group quickly.
13. As a user, I want codes regenerated as clean black-on-white images, so that gate scanners read them reliably.
14. As a user, I want to switch to the original cropped image of a code in one tap, so that I have a fallback if the regenerated one fails.
15. As a user, I want the app to automatically prefer the original when a code's payload can't be safely regenerated (binary content), so that I never show a broken code.
16. As a user, I want the code screen to go to maximum brightness and stay on, so that scanning works without fiddling.
17. As a user, I want screenshots and the recents preview blocked on sensitive screens, so that codes don't leak via screenshots.
18. As a user, I want reservations without a date (season pass, voucher, gym card) marked as undated with an optional expiry, so that they are never auto-archived.

### Quick access
19. As a user, I want a Quick Settings tile that, after biometric unlock, opens straight to the nearest upcoming event's code with a scrollable list of the following events below it, so that I reach the right code in two gestures.
20. As a user, I want to tap an event in that list to bring its code to the top, so that I can switch when two events are close together.
21. As a user, I want a notification shortly before each event (default 30 min, configurable) that opens the code directly, so that I don't need to look anything up at the gate.
22. As a user, I want the tile and notifications to show no personal details on the lock screen, so that the phone in someone else's hands reveals nothing.

### Calendar
23. As a user, I want each dated reservation (each leg for multi-leg trips) added to a calendar I choose, so that it appears in my normal planning.
24. As a user, I want calendar events to contain only title, time and place — no booking numbers, codes or names — so that minimal data reaches the calendar provider.
25. As a user, I want calendar events to be plain planning entries, and to reach the code through the pre-event notification or the Quick Settings tile, so that the calendar never needs a link or a domain.
26. As a user, I want calendar events updated or removed when the reservation is updated or deleted, so that the calendar stays truthful.

### Security
27. As a user, I want the whole app locked behind biometrics or the device credential, with a 5-minute grace window, so that an unlocked phone handed to someone does not expose my trips or codes.
28. As a user, I want opening from the tile, a notification or the calendar to require the same unlock, so that no entry point bypasses the lock.
29. As a user, I want a warning (not a block) when the device is rooted, so that I understand the weaker key protection.
30. As a user, I want my data to stay readable after I enrol a new fingerprint, so that changing biometrics never destroys my data.

### Lifecycle
31. As a user, I want reservations moved to Archive 24 h after the event ends, so that the main list shows only what's upcoming.
32. As a user, I want codes and original files of archived reservations deleted after 30 days (configurable), keeping only a light history (what, where, when), so that sensitive material doesn't accumulate.
33. As a user, I want a per-reservation "keep forever" switch, so that I can opt out of automatic deletion.
34. As a user, I want to delete any reservation immediately, so that I control my data.

### Backup
35. As a user, I want to export all data as a single file encrypted with a passphrase I choose, so that I can store it on my NAS or a USB stick.
36. As a user, I want a clear warning that a forgotten passphrase means an unrecoverable backup, so that I choose it consciously.
37. As a user, I want to import a backup on a new phone with that passphrase, so that switching phones keeps my reservations.
38. As a user, I want an optional monthly reminder when there are new reservations since the last backup, so that I don't forget.

### Diagnostics
39. As a user, I want a local log free of personal data and a "share log" action, so that I can send a log to the developer without the app having internet access.

### Portfolio / maintainer
40. As a maintainer, I want every pull request blocked unless tests, Android Lint, CodeQL, Semgrep, gitleaks and OSV-Scanner pass, so that issues are caught before merge.
41. As a maintainer, I want releases built only from `v*` tags in a protected `release` environment that requires my manual approval, so that signing cannot happen unattended.
42. As a maintainer, I want each release to ship a MobSF report, a CycloneDX SBOM and a build provenance attestation, so that anyone can verify what was built and from where.
43. As a maintainer, I want CI to fail if the **merged** manifest contains `INTERNET` or any unexpected permission, so that "no network" is a proven property, not a claim.
44. As a reviewer/recruiter, I want a STRIDE threat model and a MASVS "control → evidence" table in the repo, so that I can verify every security claim against a test or CI rule.
45. As a contributor, I want to fork and build without any environment-specific values committed, so that the repo has no secrets or personal config.

## Modules / Implementation Decisions

### Deep modules (small interface, meaningful logic, own unit-test boundary)

- **`PassExtractor`** (new). Input: a normalized shared item (PDF pages / image / text / pkpass bytes). Output: a draft reservation (codes with payload + format + label + optional original crop, title, start/end, venue, booking number, per-field confidence). ML Kit barcode scanning and text recognition sit behind interfaces so tests run on JVM fixtures without a device.
- **`PkpassParser`** (new, security-critical). Unzips `.pkpass`, reads `pass.json`, maps barcodes and fields. Hardened: max archive and entry size, max entry count, compression-ratio limit (zip bomb), path traversal rejection, strict JSON parsing. Apple signature is **not** verified; source shown as "`.pkpass`, unverified".
- **`DateTextParser`** (new). Parses dates and times in EN, FI and PL (month names, `12.12.2026`, `12/12/2026`, 24 h and 12 h). Ambiguous formats default to European order and are flagged uncertain.
- **`Vault`** (new). The only gateway to persistent data. Room + SQLCipher; database key generated once and stored wrapped by an Android Keystore key **not** bound to biometric enrolment. Owns deduplication (by code payload hash), update-by-booking-number, the keep-forever flag and deletion (including original files stored encrypted in app-private storage).
- **`RetentionPolicy`** (new, pure Kotlin). Given reservations and a clock, returns actions: archive (24 h after end), wipe codes and files (30 days after archive, configurable), skip (keep-forever, undated). Run by a periodic local worker.
- **`BackupCrypto`** (new, pure Kotlin). Export and import format: Argon2id key derivation from passphrase, AES-256-GCM, versioned header. Android backup disabled (`allowBackup=false`, data extraction rules exclude everything).

### Shallow modules (adapters and UI, integration or manual tests)

- **`ShareReceiver`**: share-sheet entry; normalizes MIME types (PDF rendering to bitmaps, images, text, pkpass) and enforces input size limits before handing to `PassExtractor`.
- **`CodeRenderer`**: regenerates codes with ZXing (QR, Aztec, PDF417, Code128, EAN, etc.); falls back to the original crop when the payload is binary or re-encoding is not round-trip safe; max brightness, keep-screen-on, `FLAG_SECURE`.
- **`AppLock`**: AndroidX Biometric (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL`), 5-minute session with an injected clock; guards every entry point (launcher, tile, notification, calendar intent). Root detection → warning banner only.
- **`CalendarBridge`**: writes events through `CalendarContract` (requires calendar permissions) with minimal data and no deep link of any kind; one event per leg; updates and deletes with the reservation.
- **`ReminderScheduler`**: local notification before each event, opening the code screen; no personal data visible on the lock screen.
- **UI** (Jetpack Compose): upcoming list, archive, code screen (nearest on top + scrollable upcoming list), review & save, manual entry, settings (retention periods, reminder lead time, backup), Quick Settings tile.
- **Logging**: local rotating log without personal data; exported only via the share sheet.

### Notable technical decisions

- Kotlin + Jetpack Compose, minSdk 31, single module to start.
- **No `INTERNET` permission**. ML Kit's transitively merged network permissions are stripped with `tools:node="remove"`; verified by a CI test on the merged manifest. No analytics, no crash reporting SDK.
- Bundled (not Play-Services-downloaded) ML Kit models so extraction works offline.
- Codes with rotating or dynamic content (e.g. Ticketmaster SafeTix) are not supported.
- Environment-specific values (none expected now) come from `local.properties` / CI variables, never from the repo.
- Signing keystore lives in GitHub Secrets scoped to the protected `release` environment; an offline copy is kept in a password manager. Losing it means no updates for installed builds.
- Security target: OWASP MASVS-L1 in full plus selected L2 controls (storage encryption, biometric gate, `FLAG_SECURE`, root warning). MASVS-R (obfuscation, anti-tamper) is deliberately not targeted for an open-source app.
- License Apache 2.0; README notes that ML Kit is a closed-source Google component under its own terms. CI checks dependency licenses from the SBOM.

### Resolved before implementation

- **Calendar deep-link prototype (2026-12-20, Motorola Razr 60 Ultra, Google Calendar)**: `CUSTOM_APP_PACKAGE` / `CUSTOM_APP_URI` are stored by the provider, but Google Calendar shows no "open in app" action; a `keeptix://` URI in the description is not linkified. Decision: calendar events carry no deep link; the pre-event notification and the Quick Settings tile are the only paths to a code. Prototype source (outside the repo): `~/AI/Keeptix/prototype/calendar-custom-app/`.
- **Calendar entries by button only (2026-12-20, owner decision)**: nothing is written to a calendar automatically. A dated reservation offers "Add to calendar", which opens the user's calendar app prefilled with title, time and place (`Intent.ACTION_INSERT`); Keeptix holds no calendar permission. Story 23 becomes opt-in per reservation; story 26 (keeping entries in sync) is dropped, since Keeptix cannot see the entries it helped create.
- **Name**: "Keeptix" checked on GitHub and the web on 2026-12-20, with no collisions found.

## Testing Decisions

- **Good tests assert external behaviour through a module's public interface**, not internals: given a fixture file, `PassExtractor` returns these fields; given a clock and reservations, `RetentionPolicy` returns these actions.
- **Unit tests (JVM)** for every deep module:
  - `PassExtractor`: fixture corpus (anonymized PDFs, screenshots, texts, pkpass) with expected drafts; ML Kit replaced by fakes at the interface.
  - `PkpassParser`: valid passes, plus malicious archives (zip bomb, path traversal, oversized entries, malformed JSON). **Fuzz tests** (Jazzer) run in CI.
  - `DateTextParser`: table-driven cases per language and format, including ambiguous ones.
  - `Vault`: dedupe, update-by-booking-number, keep-forever, cascade delete of files; runs against an in-memory or Robolectric database.
  - `RetentionPolicy`: time-travel tests with an injected clock, edge cases (undated, multi-leg ends, keep-forever toggled late).
  - `BackupCrypto`: round-trip, wrong passphrase, tampered ciphertext, version mismatch.
- **Instrumented/integration tests** for `AppLock` session window (fake clock), `CodeRenderer` round-trip (render → decode equals payload) and `CalendarBridge` against the device provider.
- **Security tests as CI rules** (each row of the MASVS "control → evidence" table points to one):
  - merged manifest permission allow-list (fails on `INTERNET`);
  - `allowBackup=false` and data-extraction rules check;
  - `FLAG_SECURE` on sensitive screens (UI test);
  - no plaintext database on disk (test opens the DB file without a key and expects failure);
  - gitleaks, CodeQL, Semgrep, OSV-Scanner on every PR; MobSF on release.
- **Manual checks** per release: gate-scan of a regenerated code with a real scanner app, Quick Settings tile flow, pre-event notification opening the code.

## Out of Scope

- Any backend, cloud sync or multi-device sync; sharing reservations with family inside the app.
- Gmail (or any mailbox) access; automatic ingestion from email.
- Cloud AI extraction (e.g. Claude API) or on-device LLMs (Gemini Nano).
- Rotating or dynamic codes; importing "Save to Google Wallet" links.
- `.pkpass` signature verification.
- Home-screen widget showing event details.
- Remote log upload, analytics, crash reporting.
- iOS, Flutter or KMP.
- MASVS-R (obfuscation, anti-tamper, Frida detection); DAST and dynamic testing (a candidate for a later stage).
- UI languages other than English (the date parser still handles EN, FI and PL).
- Play Store publication and the related legal and compliance work (privacy policy, CASA).
- Any personal domain (App Links, `assetlinks.json`).
- Opening the app from a calendar event (`CUSTOM_APP_*`, custom URI schemes, App Links); the prototype showed Google Calendar supports none of them without a domain.
