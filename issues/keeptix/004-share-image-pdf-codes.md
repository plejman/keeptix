# #4 Share images and PDFs → extracted codes → review & save

Type: AFK
Status: done 2026-12-20 (device: 10/10 instrumented; real cinema screenshot shared, regenerated code scanned OK)
Blocked by: #1
PRD: ../../docs/PRD.md

## What this delivers
Sharing a screenshot or PDF ticket to Keeptix finds the code(s), shows a review screen, and saves a reservation that displays a regenerated code with the original crop as fallback.

## Scope
- `ShareReceiver`: share-sheet entry for `image/*` and `application/pdf`; size limits; PDF pages rendered to bitmaps.
- `PassExtractor` (first cut): ML Kit barcode scanning (bundled model) behind an interface; returns a draft with codes, format and original crops.
- Strip ML Kit's merged network permissions (`tools:node="remove"`); the manifest test from #1 must stay green.
- Review & save screen (story 5); original crops stored encrypted in app-private storage.
- `CodeRenderer` fallback: one-tap switch to original (story 14); automatic preference for the original when the payload is binary or re-encoding is not round-trip safe (story 15).

## Definition of done
- JVM tests of `PassExtractor` with a fixture corpus (anonymized screenshots/PDFs) and a fake barcode scanner at the interface.
- Round-trip-safety rule covered by tests (binary payload → original chosen).
- Manifest permission test green with ML Kit included.
- Manual: share a real cinema/train ticket on the Razr, scan the shown code with a scanner app.
