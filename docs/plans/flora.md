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

- Done: drought now counts server days per 8x8 cell.
- Pending: crop set, irrigation and greenhouse, harvest/bonemeal tuning, benchmark, module split.

## Acceptance

- Drought advances once per day per crop.
- A greenhouse keeps crops alive through a drought.
- `./gradlew :flora:build` green.

---

[← Back to plans](index.md)
