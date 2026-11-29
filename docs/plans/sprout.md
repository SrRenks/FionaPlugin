---
title: "Plan: FionaSprout"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: FionaSprout

## Scope

Tree growth filtering and forest density.

## Tasks

1. Keep the biome/climate species list, including all vanilla trees.
2. Treat 2x2 trees as one tree.
3. Add a minimum radius per species so a forest looks like the original biome.
4. Drop saplings naturally and allow bonemeal with a cost.
5. Allow trees to grow in ruins.
6. Split the module into filter, density and commands.

## Status

- Done: minimum spacing per species (`sprout.density`, `sprout.min-tree-distance`) and density stats.
- Done: default config, validation/clamping, `SproutRules` with tests, `SproutConfigTest`, and the `SproutService` 9x9x9 foliage scan.
- Out of this cycle: 2x2 grouping, climate species list, sapling drops/bonemeal and the module split; they remain future mechanics.

## Config

| Key | Default | Meaning |
|---|---|---|
| `sprout.enabled` | true | enable the sapling filter |
| `sprout.base-chance` | 0.15 | base growth permit; aptitude scales it |
| `sprout.density` | true | enforce minimum spacing |
| `sprout.min-tree-distance` | 3 | minimum spacing in blocks |
| `sprout.stats-seconds` | 0 | periodic stats log; 0 disables |

## Acceptance

- Invalid values are clamped with a warning.
- `SproutRulesTest` and `SproutConfigTest` pass.
- `./gradlew :sprout:build` green and the runtime smoke enables Sprout.

---

[← Back to plans](index.md)
