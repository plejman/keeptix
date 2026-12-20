# #8 Quick Settings tile → nearest code with upcoming list

Type: AFK
Blocked by: #3
Status: done 2026-12-20 (device 25/25 instrumented incl. QuickContentTest + all activities lock-gated; manual on Razr: tile shows only icon + "Keeptix"; locked phone → tile → one fingerprint → nearest code, tapping an item brings its code up. Showing the code over the lock screen is impossible: System UI always unlocks the phone before a third-party tile opens anything, so the tile accepts a Keystore-proven unlock from the last 15 s instead of asking twice)
PRD: ../../docs/PRD.md

## What this delivers
Tapping the Keeptix tile, after unlock, opens straight to the nearest event's code with a scrollable list of upcoming events below it; tapping an item brings its code to the top.

## Scope
- `TileService` with a generic icon and label, no personal data (story 22).
- "Nearest" = earliest-starting event that has not ended; undated reservations excluded.
- Combined screen: code on top, upcoming list below (stories 19, 20).
- Entry goes through `AppLock`.

## Definition of done
- Unit tests for the nearest-event selection (overlapping events, ended events, undated, multi-leg).
- Manual: tile → fingerprint → code, two gestures; nothing readable on the tile itself.
