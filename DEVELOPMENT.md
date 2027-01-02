# Mini-Skidster 2.0 — C3 Final Release Development

> **NEW DEVELOPMENT BRANCH**
>
> This branch was created from `main` as a separate development workspace. It starts with the same Android application and ESP32-C3 firmware versions as `main` at the time this branch was created.
>
> The documented last fully working baseline remains on `main`. Do not merge this branch into `main` unless the project owner explicitly decides and approves the merge.

## Development objectives

1. **ARM servo speed** — investigate and improve movement speed while preserving safe, controlled operation.
2. **DRIVE startup movement** — investigate unexpected drive-motor movement during the first startup.
3. **ARM servo startup movement** — investigate unexpected arm-servo movement during the first startup.
4. **BUCKET servo startup movement** — investigate unexpected bucket-servo movement during the first startup.

## Branch rules

- Keep all ongoing Android app development versions in this branch.
- Keep all ongoing ESP32-C3 firmware development versions in this branch.
- Keep `main` as the last fully working reference baseline.
- Do not merge or copy development changes back to `main` without explicit approval.
- Work one step at a time: inspect, agree, implement, test.
- Preserve working functionality and avoid unrelated changes.
