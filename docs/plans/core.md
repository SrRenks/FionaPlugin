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

## Status

- Done: the four default configs ship in the jar and are written on first boot.
- Done: `BiomeConfigValidator` checks YAML, root, schema, species and override types; `BiomeCore` logs one warning per invalid file.
- Done: `CoreDefaultsTest` validates the four resources and rejects malformed/future-schema inputs.
- Done: `/fiona status` reads the registered `SeasonService` instead of hardcoding `NONE`.
- Done: `BiomeCore` clears domain state before each load and the binary cache restores species keys; restart keeps `biomes=67 species=22` stable.
- Done: the permission catalog in `getting-started.md` covers the open feature commands and `fiona.decay.admin`.
- Done: the unused `FionaCommand` was removed; `ApiContractTest` covers the no-op season and the four real seasons.

## Validation

- Fresh server: `plugins/FionaCore/` received `fauna.yml`, `flora.yml`, `sprout.yml`, `decay.yml`; `/fiona status` printed `fauna=true flora=true sprout=true decay-load=true ... season=NONE`.
- Malformed `fauna.yml`: one warning (`fauna.yml: YAML inválido: ...`), `fauna=false` and the other three tables still loaded.
- `./gradlew :core:build` green; `CoreDefaultsTest` 7 PASS.

## Acceptance

- Fresh `plugins/FionaCore/` receives the four yml files on first boot.
- A malformed file produces one clear warning and does not stop the other tables.
- `./gradlew build` green.
- `/fiona status` shows clock and season from the registered service.

---

[← Back to plans](index.md)
