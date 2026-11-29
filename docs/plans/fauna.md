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
- Done: module split into `FaunaAnimal`, `FaunaSettings`, `FaunaHerd`, `FaunaPersistence`, `FaunaClock`, `FaunaCounters`, `FaunaVariants`, `FaunaVitality`, `FaunaBreeding`, `FaunaSpawning`, `FaunaProducts`, `FaunaRide`, `FaunaPen` and `FaunaCommands`; `FaunaModule` is the coordinator.
- Done: per-pair/day, per-chunk/day and per-world caps, with `FaunaLimitsTest`.
- Done: 30-day balance table below.
- Done: multi-world state. Each animal stores its world; water, vitality, breeding, products and commands use the entity/sender world; spawning seeds the first world and any world with players; old states infer the world from the pen.
- Done: the two-bot harness is committed in `tools/fauna/`; its protocol blocker is recorded there and below.
- Pending: two-bot test. Mineflayer 4.39 has no protocol data for 26.3. ViaProxy and ViaVersion/ViaBackwards with a 1.21.4 client both log in and spawn, then Paper kicks with `multiplayer.disconnect.invalid_player_movement`, in flat and normal worlds and with relaxed movement thresholds. The harness lives in `tools/fauna/`; a 26.3-capable client or a Via fix is required.
- Done: flora/sprout integration through `FloraService`/`SproutService`; grazing fallback, vigor and breeding multipliers, per-chunk/day cache (ADR 0005).

## Caps

| Key | Default | Meaning |
|---|---|---|
| `breeding.max-per-pair-per-day` | 1 | successful births for the same UUID pair in one in-game day; 0 disables |
| `breeding.max-per-chunk-per-day` | 4 | successful births in one chunk in one in-game day; 0 disables |
| `spawn.max-per-world` | 80 | managed animals per world before seeding and respawn stop |

The caps count only births that reach the spawn call, apply to both `EntityBreedEvent` and the pen roll, and reset when the day changes. A blocked attempt logs `breed_blocked` with `reason=pair-cap` or `chunk-cap`.

## Foraging

- `foodAvailability` = mature `Ageable` crops within 4 blocks / 16, clamped to 0..1.
- `foliage` = logs and leaves within 4 blocks / 64, clamped to 0..1.
- Without a composter meal: `food >= 0.5` and a 50% roll graze (satiety 1, saturation +0.4, no crop consumed).
- Vigor gain x `0.9 + 0.1 * foliage`; breeding aptitude x `0.9 + 0.1 * food`.
- Both signals are cached per world, chunk and day; a missing flora/sprout plugin means 0.

## Balance (30 days)

Server: Paper 26.3, flat world, `day-seconds: 20`, `k: 0`, default pen chance `0.04`, death off. Six pigs, one composter and a water pool.

| Run | Setup | Animals | Avg vigor | Meals | Births | Deaths | Stock |
|---|---|---|---|---|---|---|---|
| unmaintained | composter starts at 7, no water after setup | 6 | 0.20 | 7 | 0 | 0 | 0 |
| maintained | water pool, composter refilled to 7 and `trough` re-registered each day | 10 | 0.779 | 61 | 4 | 0 | 4 |

The maintained run hit the expected pen rate without reaching the chunk cap (4 births in 30 days, all at the same pen). The unmaintained run is the starvation floor: vigor hits the 0.2 floor and no birth happens without stock.

## Acceptance

- No animal dies from neglect with the default config.
- Two bots can feed and breed the same pair without duplicating the event. **Blocked by bot protocol support; recorded as pending.**
- `./gradlew :fauna:build` green.

---

[← Back to plans](index.md)
