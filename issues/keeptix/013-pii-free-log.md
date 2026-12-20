# #13 PII-free local log with share action

Type: AFK
Blocked by: #1
PRD: ../../docs/PRD.md

## What this delivers
The app keeps a small rotating local log with no personal data, and the user can send it via the share sheet — the only diagnostics path, since the app has no internet.

## Scope
- Logging wrapper with a redaction policy (no titles, venues, payloads, booking numbers; IDs hashed).
- Rotating file in app-private storage, size-capped.
- Settings → "Share log" (story 39).

## Definition of done
- Unit tests: redaction of known sensitive fields; rotation cap.
- A lint/Semgrep rule forbidding direct `android.util.Log` calls outside the wrapper.
