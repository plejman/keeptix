# #5 OCR fields, multilingual dates and shared text

Type: AFK
Blocked by: #4
Status: done 2026-12-20 (device 13/13 instrumented; real cinema ticket screenshot → date, venue, seats prefilled, film not on ticket; FI + PL confirmation texts → title, venue, date, booking prefilled)
PRD: ../../docs/PRD.md

## What this delivers
Shared tickets arrive with title, date/time, venue and booking number prefilled; uncertain fields are highlighted; plain shared text (e.g. a restaurant confirmation) also becomes a reservation.

## Scope
- `PassExtractor`: ML Kit text recognition (bundled) + rules for title, venue, booking number; per-field confidence.
- `DateTextParser`: EN, FI, PL month names and numeric formats, 24 h / 12 h; ambiguous numeric dates default to European order and are flagged (story 6).
- `ShareReceiver` accepts `text/plain` (story 3).
- Review screen highlights uncertain fields.

## Definition of done
- Table-driven `DateTextParser` tests per language and format, including ambiguous cases.
- `PassExtractor` fixture tests assert extracted fields and confidence flags.
- Manual: share a Finnish and a Polish confirmation email text.
