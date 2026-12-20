# #16 Legs with their own times

Type: AFK
Blocked by: #7
PRD: ../../docs/PRD.md

## What this delivers
A multi-leg reservation (e.g. two flights, an outbound and return train) keeps a start/end time per leg, so reminders and the upcoming list follow the next leg rather than the whole trip.

## Scope
- Split out of #7 on 2026-12-20: #7 ships one label per code ("Leg 1 HEL→LHR"); per-leg times need their own model and UI.
- `Vault`: optional start/end per code (or a leg entity grouping codes), migration from the #7 schema.
- Upcoming list and code screen order legs by time; the current leg is shown first.
- Reminders (#9) and calendar events (#10) per leg.

## Definition of done
- `Vault` tests: legs read back with their times; a reservation whose first leg has ended still lists while a later leg is upcoming.
- Manual: share a two-leg boarding pass PDF.
