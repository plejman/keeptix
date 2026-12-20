# #10 "Add to calendar" button per reservation

Type: AFK
Blocked by: #7
Status: done 2026-12-20 (unit: CalendarEntryTest 4; manual on Razr: button opened Google Calendar prefilled with title, time and place only; saved event visible on the desktop)
PRD: ../../docs/PRD.md

## What this delivers
A dated reservation's code screen has an "Add to calendar" button that opens the user's calendar app with a plain entry prefilled (title, time, place); the user picks the calendar and saves it there.

## Scope
- Decision 2026-12-20 (owner): nothing is added automatically; one button per reservation, through `Intent.ACTION_INSERT` on `CalendarContract.Events`. Keeptix holds no calendar permission.
- Minimal data only: no booking numbers, codes, seats, names, and no deep link of any kind (stories 24, 25; prototype result in PRD).
- Consequence: edits and deletes in Keeptix do not follow into the calendar (story 26 dropped); the user changes the calendar entry by hand.
- One entry per reservation; per-leg entries wait for #16.

## Definition of done
- Unit test asserting the entry carries title, time and place, and never the booking number, code payload or seat label; undated reservations have no entry.
- Manual: the button opens Google Calendar prefilled on the Razr; the saved event shows on the desktop.
