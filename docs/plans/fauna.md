---
title: "Plan: FionaFauna"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: FionaFauna

## Scope

Animal vigor, breeding, spawning and integration with the other modules.

## Tasks

1. Make starvation/dehydration death an option, off by default.
2. Measure the 30-day curve and record the balance table.
3. Add a two-bot test for shared breeding and feeding.
4. Cap breeding per pair and per chunk; cap spawns per chunk and per world.
5. Include the hoglin in the Nether rules with the same vigor model.
6. Read food availability from flora and foliage from sprout through `api`.
7. Split `FaunaModule` into herd registry, vitality, breeding, spawning, ride and commands.

## Status

- Done: optional neglect death (off by default), hoglin in the Nether rules, spawn cap per chunk.
- Pending: two-bot test, 30-day balance table, breeding caps, flora/sprout integration, module split.

## Acceptance

- No animal dies from neglect with the default config.
- Two bots can feed and breed the same pair without duplicating the event.
- `./gradlew :fauna:build` green.

---

[← Back to plans](index.md)
