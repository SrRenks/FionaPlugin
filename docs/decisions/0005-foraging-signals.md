---
title: "ADR 0005: foraging signals between flora, sprout and fauna"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0005: foraging signals between flora, sprout and fauna

## Context

Fauna needs local food and canopy data, but it must not import flora or sprout. Scanning the world per animal per tick would be too expensive, and consuming farm blocks would make the two modules fight over the same block.

## Decision

- `api` exposes `FloraService.foodAvailability(world, x, y, z, radius)` and `SproutService.foliage(...)`, both read-only and returning 0..1.
- `FionaServices.flora()` and `.sprout()` return `null` when the plugin is absent.
- Flora counts mature `Ageable` crops within 4 blocks and divides by 16; sprout counts logs and leaves within 4 blocks and divides by 64. Both clamp to 0..1 and return 0 for unloaded chunks.
- Fauna caches each signal per world, chunk and in-game day, so a chunk is scanned at most once per signal per day.
- Gameplay formulas:
  - no composter meal and `food >= 0.5` with a 50% roll: the animal grazes (satiety 1, saturation +0.4, `graze` event, no crop consumed);
  - vigor gain is multiplied by `0.9 + 0.1 * foliage`;
  - breeding aptitude is multiplied by `0.9 + 0.1 * food`.
- The signals are optional: without the plugins, both values are 0 and the previous composter-only behavior remains.

## Consequences

- Fauna depends on `api`, not on flora or sprout.
- The scan is bounded to 9x9x9 blocks and cached; a dense farm or forest moves the multiplier, not the block state.
- Balance is expressed by two explicit formulas instead of hidden coupling.
- Flora and sprout can evolve their internal data without changing the contract.

---

[← Back to decisions](index.md)
