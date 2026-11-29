---
title: "Plan: FionaFlora"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: FionaFlora

## Scope

Crop growth, drought, harvest and biome aptitude.

## Tasks

1. Count drought per server day, not per growth event.
2. Support farmland crops plus melon and pumpkin; leave the rest vanilla.
3. Farmland dries; water channels irrigate; a glass roof protects from drought.
4. Harvest bonus and bonemeal risk per biome.
5. Crop death only after prolonged drought, with a visual warning first.
6. Benchmark 1,000 crops in a single tick.
7. Split the module into growth, drought, harvest and commands.

## Status

- Done: drought counts server days per 8x8 cell.
- Done: config ships with `crop.enabled`, `base-chance` and `dry-limit`; invalid values are clamped with a warning.
- Done: growth permit, harvest multiplier and drought are pure `FloraRules` with `FloraRulesTest`; `FloraConfigTest` checks the shipped config.
- Done: `FloraService` is registered and the 9x9x9 scan is bounded by loaded chunks.
- Out of this cycle: crop allowlist, greenhouse/irrigation, visual warning and the module split; they remain future mechanics, not blockers for the current config scope.

## Config

| Key | Default | Meaning |
|---|---|---|
| `crop.enabled` | true | enable the crop rules; false leaves growth/harvest vanilla |
| `crop.base-chance` | 0.20 | base growth permit; aptitude/soil/light scale it |
| `crop.dry-limit` | 3 | server days of dry farmland before death |

## Acceptance

- Drought advances once per day per crop.
- Invalid values are clamped; the default config loads.
- `FloraRulesTest` and `FloraConfigTest` pass.
- `./gradlew :flora:build` green and the runtime smoke enables Flora.

---

[← Back to plans](index.md)
