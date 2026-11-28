---
title: "Plan: decay closeout"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: decay closeout

Split `DecayModule` by responsibility, then run the fast-forward field campaign. Each step is a branch and a PR with a green build.

## Split sequence

| Step | Extract | Status |
|---|---|---|
| 1 | `Strain` and `DecayCounters` | done |
| 2 | `DecayRegistry` (materials, `key`) | done; the `registered` map stays in the module for now |
| 3 | `SweepEngine`: `sweep`, `applyStrain`, `breakNow`, `breakChain`, `liveBlock`, `rateAt`, `exposureOf`, `cosmeticWear`, `policyKind`, `touchesRedstone` | next |
| 4 | `ChunkDebtQueue`: `processChunkQueue`, `chunkBudget`, with a settle callback from `SweepEngine` | after 3 |
| 5 | `HotspotService`: `advanceHotspots`, TTL, ruin entities, particles, repetition | pending |
| 6 | `CrackOverlay`: `renderCracks` and the network overlay | pending |
| 7 | `RepairService`: `onRepair`, `repairWorst`, `repairArea`, `crackCleared` | pending |
| 8 | `DecayPersistence`: `saveState`, `loadState`, hotspot serialization | pending |
| 9 | `DecayCommands`: import, simulate, resync, classify, damage, policy | pending |
| 10 | `StructureClassifier`: utility/decoration classifiers extracted; `classify`, dirty queue and profile variables remain | started |

The queue depends on `applyStrain`, which is why `SweepEngine` comes first. Every step keeps behaviour identical and merges only with `./gradlew build` green.

## Fast-forward campaign

Config: `interval-seconds: 1200`, `damage-per-hit: 0.08`, `signal-ttl-seconds: 0`, `chunks-per-sweep: 4`, `house-detection: false`, restart between runs (never `/reload`).

| Scenario | Setup and assertion |
|---|---|
| S1 unloaded-chunk debt | import a wall at x=3000 with no player nearby; `simulate 20`; four chunks settle while the queued one repays its backlog in one hit |
| S2 levels and rupture | one plank, `simulate 8` ten times; ten ascending levels, hotspot at 0.25 with `needed=4`, four signals, `RACHADURA`, one break at damage >= 1.0 and `damage = -1` |
| S3 resync | 13x9 wall, `simulate 3`, replace 45 blocks (one stone), `/decay resync 32`; `restored=1 pruned=44`, restored block at 0.0 |
| S4 wall network | hollow 13x9x3 wall, `simulate 22` then `simulate 11`; signals only on the mid-Z plane at `CrackNetwork.build(13,9,clusterId*131)` cells, `needed=11`, `cracks=0` without a player |

Pass in all scenarios: no exception or WARN in `latest.log`, counters match, visible crack is connected.

## Alignment

`docs/plans/decay.md`, `docs/decisions/0003-crack-model.md` and `0004-clay-repair.md` must match the shipped config names and behavior.

---

[← Back to plans](index.md)
