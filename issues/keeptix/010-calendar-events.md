# #10 Calendar events per leg, kept in sync

Type: AFK
Blocked by: #7
PRD: ../../docs/PRD.md

## What this delivers
Each dated reservation (each leg of a multi-leg trip) appears as a plain event in a calendar the user picks, with title, time and place only, and follows edits and deletes.

## Scope
- `CalendarBridge` via `CalendarContract`; runtime calendar permissions; calendar picker in settings (story 23).
- Minimal data only: no booking numbers, codes, names, and no deep link of any kind (story 24, 25; prototype result in PRD).
- Update/delete events with the reservation (story 26); store event IDs in `Vault`.

## Definition of done
- Instrumented tests against the device calendar provider: insert, update, delete, multi-leg.
- Test asserting event description/title never contain booking number or code payload.
- Manual: event appears in Google Calendar on the Razr and desktop.
