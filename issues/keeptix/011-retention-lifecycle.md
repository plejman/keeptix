# #11 Retention: archive, wipe, keep forever, undated

Type: AFK
Blocked by: #4
PRD: ../../docs/PRD.md

## What this delivers
Past reservations move to Archive 24 h after they end; their codes and original files are wiped after 30 days unless "keep forever" is on; undated passes are never auto-archived.

## Scope
- `RetentionPolicy` (pure Kotlin): reservations + clock → actions (archive, wipe, skip) (stories 31–33, 18).
- Periodic local worker applying the actions through `Vault` (cascade-delete of encrypted original files).
- Archive screen; keep-forever toggle; undated flag with optional expiry; immediate delete (story 34).
- Settings for both periods.

## Definition of done
- Time-travel unit tests for `RetentionPolicy` (undated, multi-leg end, keep-forever toggled late, settings changed).
- `Vault` test: wipe removes codes and files from disk, keeps the light history.
- Manual: shift device time or use a debug hook to see archive and wipe happen.
