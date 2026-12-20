# #8 Quick Settings tile → nearest code with upcoming list

Type: AFK
Blocked by: #3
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
