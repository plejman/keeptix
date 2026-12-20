# #3 App lock: biometric gate on every entry point

Type: AFK
Status: done 2026-12-20 (device: 7/7 instrumented, manual unlock, 5-min grace, new fingerprint keeps data)
Blocked by: #1
PRD: ../../docs/PRD.md

## What this delivers
Opening the app by any route asks for biometrics or the device credential, then stays unlocked for 5 minutes; rooted devices show a warning.

## Scope
- `AppLock`: AndroidX Biometric (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL`), 5-minute session with an injected clock; lock on process death.
- Gate applied centrally so launcher, notification, tile and share-sheet entries all pass through it (stories 27, 28).
- Data stays readable after enrolling a new fingerprint (story 30) — the vault key is not biometric-bound.
- Root detection → non-blocking warning banner (story 29).

## Definition of done
- Unit tests for the session window with a fake clock (just before / after 5 min, process restart).
- Instrumented test: launching any exported activity without unlock shows the lock, never content.
- Manual check on device: enrol an extra fingerprint, data still opens.
