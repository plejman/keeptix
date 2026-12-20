# #9 Pre-event notification that opens the code

Type: AFK
Blocked by: #3
Status: done 2026-12-20 (unit: ReminderPlanTest 8; device 26/26 instrumented; manual on Razr: permission banner → allow; event saved 25 min ahead notified at once; event 32 min ahead notified by the inexact alarm (20:53 target, 2-min window) on the locked phone, tap → unlock → code. Follow-up: locking the phone now ends the app session; a reminder opens the tile screen, which accepts a fresh device unlock, so one fingerprint, verified manually. Legs are in #16)
PRD: ../../docs/PRD.md

## What this delivers
Before each dated event (default 30 min, configurable) a notification appears; tapping it unlocks and opens that reservation's code. Nothing personal shows on the lock screen.

## Scope
- `ReminderScheduler`: exact-enough alarms or WorkManager, rescheduled on boot, time zone change and reservation edits; one per leg.
- Notification visibility private, with a generic public version for the lock screen (story 22).
- Settings: lead time (story 21).
- Notification permission request flow (Android 13+).

## Definition of done
- Unit tests for scheduling decisions (edits, deletes, legs, past events) with a fake clock.
- Manual: create an event 31 min ahead, notification appears, opens the code after unlock; lock-screen shows only the generic text.
