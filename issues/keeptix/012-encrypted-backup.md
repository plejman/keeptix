# #12 Passphrase-encrypted backup export and import

Type: AFK
Blocked by: #4
PRD: ../../docs/PRD.md

## What this delivers
The user exports everything (including original files) to one passphrase-encrypted file via the share sheet and can import it on another phone; an optional monthly reminder nudges when there are new reservations.

## Scope
- `BackupCrypto` (pure Kotlin): Argon2id KDF, AES-256-GCM, versioned header.
- Export through the share sheet; import via file picker or share (stories 35, 37).
- Clear warning that a forgotten passphrase is unrecoverable (story 36).
- Optional monthly reminder when new reservations exist since the last export (story 38).

## Definition of done
- Unit tests: round-trip, wrong passphrase, tampered ciphertext, truncated file, unknown version.
- Instrumented test: export → wipe app data → import restores reservations and files.
- Manual: export to TrueNAS share, import on a second device or after reinstall.
- Manual: export shared to the Bitwarden app (Vaultwarden) as a file attachment / Send, then downloaded on the new phone and imported. The app itself never uploads anything (no `INTERNET`); the share sheet hands the file to Bitwarden.
