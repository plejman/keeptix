# #11 Retention: archive, wipe, keep forever, undated

Type: AFK
Blocked by: #4
Status: done 2026-12-20 (unit: RetentionPolicyTest 9; device 29/29 instrumented incl. wipe, keep-forever/expiry and migration 3→4; manual on Razr: 40-day-old item archived and wiped, keep forever survives a 7-day setting, ended item stays on the list as "Ended", undated voucher shows its expiry)
PRD: ../../docs/PRD.md

## What this delivers
Past reservations move to Archive 24 h after they end; their codes and original files are wiped after 30 days unless "keep forever" is on; undated passes are never auto-archived.

## Scope
- `RetentionPolicy` (pure Kotlin): reservations + clock → actions (archive, wipe, skip) (stories 31–33, 18).
- Periodic local run applying the actions through `Vault` (cascade-delete of encrypted original files): on app start, on settings change and once a day by an inexact alarm. WorkManager was not used: it would add wake-lock, foreground-service and network-state permissions.
- Ended reservations stay on the main list marked "Ended" until archived (owner decision 2026-12-20); wiping also removes the booking number.
- Archive screen; keep-forever toggle; undated flag with optional expiry; immediate delete (story 34).
- Settings for both periods.

## Definition of done
- Time-travel unit tests for `RetentionPolicy` (undated, multi-leg end, keep-forever toggled late, settings changed).
- `Vault` test: wipe removes codes and files from disk, keeps the light history.
- Manual: shift device time or use a debug hook to see archive and wipe happen.
