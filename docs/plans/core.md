---
title: "Plan: FionaCore"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: FionaCore

## Scope

Runtime services and shared configuration. Clock, seasons stub and command base are done.

## Tasks

1. Ship the default biome configs (`fauna.yml`, `flora.yml`, `sprout.yml`, `decay.yml`) from the jar so a fresh server has rates.
2. Validate missing or malformed configs at boot and log one clear warning per file.
3. Document the permission catalog in `docs/getting-started.md`.
4. Keep `/fiona status` reporting clock, season and loaded biome tables.
5. Add a startup test that loads the defaults with `CoreClock` and `BiomeCore`.

## Acceptance

- Fresh `plugins/FionaCore/` receives the four yml files on first boot.
- `./gradlew build` green.
- `/fiona status` shows clock and season.

---

[← Back to plans](index.md)
