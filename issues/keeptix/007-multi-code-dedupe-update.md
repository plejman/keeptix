# #7 Multi-code reservations, duplicates and updates

Type: AFK
Blocked by: #4
Status: done 2026-12-20 (device 22/22 instrumented incl. CodePagerTest swipe + Vault dedupe/merge/booking/update; manual: synthetic 4-seat PDF → 4 labelled codes saved, swipe 1/4→2/4, second share → "Already saved"; update-by-booking flow covered by Vault test only, not manually; legs with times split to #16)
PRD: ../../docs/PRD.md

## What this delivers
One reservation can hold several labelled codes shown with swipe (1/4, 2/4…); sharing the same ticket twice offers merge, and a new document with the same booking number offers update.

## Scope
- `Vault` schema: reservation → N codes (label per code: seat, leg, passenger) (stories 10, 11). Legs with their own times moved to #16.
- Code screen pager (story 12).
- Dedupe by code payload hash with merge / keep both (story 8); update-by-booking-number flow (story 9).
- Migration from the #1 schema (single code → list).

## Definition of done
- `Vault` unit tests: dedupe, merge, update-by-booking-number, migration from the #1 schema.
- UI test: swipe between codes, labels visible.
- Manual: share a 4-seat cinema PDF, then share it again.
