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

- Done: minimum spacing per species (config `sprout.density`, `sprout.min-tree-distance`), density stats.
- Pending: 2x2 grouping, species list by climate, sapling drops, bonemeal, module split.

## Acceptance

- A plains sapling cannot become a spruce.
- Two saplings of a 2x2 tree count as one attempt.
- `./gradlew :sprout:build` green.

---

[← Back to plans](index.md)
