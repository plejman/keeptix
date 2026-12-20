# #6 Hardened .pkpass import

Type: AFK
Blocked by: #4
PRD: ../../docs/PRD.md

## What this delivers
Sharing a `.pkpass` file imports code, title, date and venue exactly, without OCR, and malicious archives are rejected safely.

## Scope
- `PkpassParser`: unzip with limits (archive size, entry size, entry count, compression ratio), path traversal rejection, strict JSON parsing of `pass.json`, barcode + field mapping.
- No signature verification; reservation marked "source: .pkpass, unverified".
- `ShareReceiver` accepts `application/vnd.apple.pkpass` (and the file extension fallback).

## Definition of done
- Unit tests: valid passes from fixtures; zip bomb, traversal (`../`), oversized entry, too many entries, malformed JSON all rejected with a clear error.
- Jazzer fuzz target for `PkpassParser` runs in CI (time-boxed) and on the PR gate once #2 exists.
- Manual: import a real `.pkpass` (airline or cinema).
