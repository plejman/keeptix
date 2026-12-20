# #7 Multi-code reservations, duplicates and updates

Type: AFK
Blocked by: #4
PRD: ../../docs/PRD.md

## What this delivers
One reservation can hold several labelled codes shown with swipe (1/4, 2/4…); sharing the same ticket twice offers merge, and a new document with the same booking number offers update.

## Scope
- `Vault` schema: reservation → N codes (label per code: seat, leg, passenger) and optional legs with their own times (stories 10, 11).
- Code screen pager (story 12).
- Dedupe by code payload hash with merge / keep both (story 8); update-by-booking-number flow (story 9).
- Migration from the #1 schema (single code → list).

## Definition of done
- `Vault` unit tests: dedupe, merge, update-by-booking-number, migration from the #1 schema.
- UI test: swipe between codes, labels visible.
- Manual: share a 4-seat cinema PDF, then share it again.
