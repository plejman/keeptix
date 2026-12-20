# #15 Threat model and MASVS control → evidence table

Type: AFK
Blocked by: #3, #6, #12, #14
PRD: ../../docs/PRD.md

## What this delivers
The repo documents a STRIDE threat model and an OWASP MASVS table where every claimed control links to the test or CI rule that proves it.

## Scope
- `docs/threat-model.md`: assets, trust boundaries (share-sheet input, calendar provider, backup file, CI/supply chain), STRIDE per boundary, mitigations.
- `docs/masvs.md`: MASVS-L1 in full + selected L2 controls; each row → test path or workflow job; explicit non-goals (MASVS-R).
- README security section linking both.

## Definition of done
- Every table row links to an existing test or workflow job (a script checks the links resolve).
- Reviewed against the PRD's Out of Scope so nothing is claimed that was dropped.
