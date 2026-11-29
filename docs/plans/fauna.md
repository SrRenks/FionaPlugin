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
3. Add a shared-breeding test for two feeders, with a deterministic server-side fixture and optional bots for the input layer.
4. Cap breeding per pair and per chunk; cap spawns per chunk and per world.
5. Include the hoglin in the Nether rules with the same vigor model.
6. Read food availability from flora and foliage from sprout through `api`.
7. Split `FaunaModule` into herd registry, vitality, breeding, spawning, ride and commands.

## Status

- Done: optional neglect death (off by default), hoglin in the Nether rules, spawn cap per chunk.
- Done: module split into `FaunaAnimal`, `FaunaSettings`, `FaunaHerd`, `FaunaPersistence`, `FaunaClock`, `FaunaCounters`, `FaunaVariants`, `FaunaVitality`, `FaunaBreeding`, `FaunaSpawning`, `FaunaProducts`, `FaunaRide`, `FaunaPen` and `FaunaCommands`; `FaunaModule` is the coordinator.
- Done: per-pair/day, per-chunk/day and per-world caps, with `FaunaLimitsTest` including the same chunk in another world.
- Done: `FaunaSettings` clamps every numeric config (days, caps, chances, water radius) and `FaunaSettingsTest` covers defaults and invalid values.
- Done: 30-day balance table below.
- Done: multi-world state. Each animal stores its world; water, vitality, breeding, products and commands use the entity/sender world; spawning seeds the first world and any world with players; old states infer the world from the pen.
- Done: the two-bot harness is committed in `tools/fauna/`; its protocol blocker is recorded there and below.
- Done: shared-breeding acceptance. `tools/fauna/breedtest.sh` runs `fastforward 1`, plants a 5x5 mature wheat farm (FionaFlora gives food 1.0), summons two pigs, sets vigor and merges `InLove:600`; one `breed` event and one baby are required (ADR 0006). Server: Paper 26.3 and 26.1.2, no player connected, default `spigot.yml`, 5x5 mature wheat + FionaFlora, `breed` delta 1, `animals=3`, `day=1`, no WARN/ERROR.
- Optional input-layer harness: mineflayer has no 26.3 protocol. A 26.1 client connects to a real Paper 26.1.2 server, spawns and hand-feeds; the vanilla feed-to-love path still did not reproduce (InLove stayed 0). The harness is in `tools/fauna/`; it is not a gate. The 26.1 client is the lab; the server-side fixture and 26.3 smoke are the gates.
- Done: flora/sprout integration through `FloraService`/`SproutService`; grazing fallback, vigor and breeding multipliers, per-chunk/day cache (ADR 0005).

## Caps

| Key | Default | Meaning |
|---|---|---|
| `breeding.max-per-pair-per-day` | 1 | successful births for the same UUID pair in one in-game day; 0 disables |
| `breeding.max-per-chunk-per-day` | 4 | successful births in one chunk in one in-game day; 0 disables |
| `spawn.max-per-world` | 80 | managed animals per world before seeding and respawn stop |

The caps count only births that reach the spawn call, apply to both `EntityBreedEvent` and the pen roll, and reset when the day changes. A blocked attempt logs `breed_blocked` with `reason=pair-cap` or `chunk-cap`.

## Hand feeding

Food is species-specific: pigs eat carrot/potato/beetroot; cows and sheep eat wheat;
chickens eat seeds; rabbits eat carrot/golden carrot/dandelion; horses eat golden
apple/golden carrot/apple/wheat/sugar/hay; hoglins eat crimson fungus. The plugin
records satiety but lets vanilla consume the item and set love.

Animals target a free standable block beside a composter and eat within 1.5 blocks;
they no longer need to climb on top.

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
| maintained (fixed cache, seasons, NoAI) | 6 pigs in a fence pen, composter refilled daily, 30 × `fastforward 1` | 12 | 0.997 | 79 | 6 | 0 | 3 |

The maintained run hit the expected pen rate without reaching the chunk cap (4 births in 30 days, all at the same pen). The unmaintained run is the starvation floor: vigor hits the 0.2 floor and no birth happens without stock.

The last row is the G6 rerun with the cache fix and FionaSeasons; the Nether pig test added a 13th animal. The cache now reports `biomes=67 species=22` after restart.

## Acceptance

- No animal dies from neglect with the default config.
- A server-side fixture puts the same pair in love and produces exactly one breed event and one baby (ADR 0006).
- The optional two-client harness covers the input layer when a 26.3-capable client exists; it is not a gate.
- `./gradlew :fauna:build` green.

---

[← Back to plans](index.md)

## Bot protocol study

A 26.3 alias spike reached login but failed on login/configuration packet schemas; see [bot-26.3-port.md](bot-26.3-port.md) and ADR 0008. No bot fork is carried.
