---
title: "Architecture"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "quarterly"
---
<!-- type: explanation -->

# Architecture

Fiona is a set of Paper plugins that share one library. Gameplay logic lives in modules; shared contracts live in `api`.

## Modules

| Module | Responsibility |
|---|---|
| `api` | `EcoModule`, `BiomeService`, `ServerClock`, `SeasonService`, `FloraService`, `SproutService` |
| `core` | plugin runtime, biome data, cache, `/fiona` |
| `fauna` | animal vigor, saturation, breeding, spawning |
| `flora` | crop growth, drought, harvest |
| `sprout` | tree growth filter and forest density |
| `seasons` | `SeasonService` implementation: four-season calendar and factors |
| `decay` | structure registry, hotspots, cracks, repair |

## Dependency rules

- `api` depends on Paper API only.
- `core` depends on `api`.
- Feature modules depend on `api`, never on `core`.
- No feature module depends on another feature module.

## Data flow

1. A player places a block; `decay` registers it and updates its cluster.
2. A periodic sweep adds damage based on biome, exposure, profile and care.
3. Damage opens a hotspot; signals appear and the player removes them. Clusters are classified as junk, house, monument, decoration or redstone before the rate is applied.
4. The crack network grows; clay repairs it.
5. `core` publishes biome data, the server clock and a no-op `SeasonService` to every module.

## Seasons

`SeasonService` lives in `api` with a no-op implementation. `ServerClock` is persisted in `clock.yml` by core and read through `FionaServices.clock()`; decay and fauna no longer keep local counters. The future `seasons` plugin registers a real service; no module depends on it directly.

`FloraService` and `SproutService` are optional read-only signals. Flora publishes mature crop coverage and sprout publishes log/leaf coverage; fauna caches both per chunk and day and applies the formulas from ADR 0005. Missing plugins mean 0, not a hard dependency.

---

[← Back to docs index](index.md)

## Paper targets

- Default build: Paper API `26.1.2` (`paperApi` in `gradle.properties`).
- Production runtime: Paper `26.3`; CI builds it with
  `-PpaperApi=26.3.build.263-stable` and runs a real server smoke.
- The 26.1.2 client lab uses two 26.1 bots. It does not replace the 26.3 smoke.

## Season effects

`seasons` registers `SeasonService` over the core no-op. Flora and Sprout scale
growth, Fauna scales breeding aptitude, and Decay scales its rate through
`SeasonFactors`; missing seasons falls back to 1.0.

## Decay tracker

`StructureTracker` keys include the world name. The same coordinate in the
overworld and the Nether cannot merge into one cluster.
