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
| 3 | `SweepEngine`: `sweep`, `settle`, `breakNow`, `breakChain`, `liveBlock`, `rateAt`, `exposureOf`, `cosmeticWear`, `policyKind` | done |
| 4 | `ChunkDebtQueue`: `processChunkQueue`, `chunkBudget`, with a settle callback from `SweepEngine` | done |
| 5 | `HotspotService`: `advanceHotspots`, TTL, ruin entities, particles, repetition | done |
| 6 | `CrackOverlay`: `renderCracks` and the network overlay | done |
| 7 | `RepairService`: `onRepair`, `repairWorst`, `repairArea`, `crackCleared` | done |
| 8 | `DecayPersistence`: `saveState`, `loadState`, hotspot serialization | done |
| 9 | `DecayCommands`: import, simulate, resync, classify, damage, policy | done |
| 10 | `StructureClassifier`: utility/decoration classifiers, `classify`, `maybeClassify` and the dirty queue | done |

The queue depends on `settle`, which is why `SweepEngine` comes first. Every step keeps behaviour identical and merges only with `./gradlew build` green.

## Fast-forward campaign

Config: `interval-seconds: 1200`, `damage-per-hit: 0.08`, `signal-ttl-seconds: 0`, `chunks-per-sweep: 4`, `house-detection: false`, restart between runs (never `/reload`).

| Scenario | Setup and assertion |
|---|---|
| S1 unloaded-chunk debt | import a wall at x=3000 with no player nearby; `simulate 20`; four chunks settle while the queued one repays its backlog in one hit |
| S2 levels and rupture | one plank, `simulate 8` ten times; ten ascending levels, hotspot at 0.25 with `needed=4`, four signals, `RACHADURA`, one break at damage >= 1.0 and `damage = -1` |
| S3 resync | 13x9 wall, `simulate 3`, replace 45 blocks (one stone), `/decay resync 32`; `restored=1 pruned=44`, restored block at 0.0 |
| S4 wall network | hollow 13x9x3 wall, `simulate 22` then `simulate 11`; signals only on the mid-Z plane at `CrackNetwork.build(13,9,clusterId*131)` cells, `needed=11`, `cracks=0` without a player |

Pass in all scenarios: no exception or WARN in `latest.log`, counters match, visible crack is connected.

## World and seasons (2026-11-29)

- `StructureTracker` keys now include the world, so identical coordinates in two worlds are distinct clusters; `StructureTrackerTest` covers 12 cases including the multiworld case.
- `SweepEngine` multiplies the block rate by `SeasonService.decayFactor(world)`; the default is 1.0 without FionaSeasons.
- Runtime smoke: five planks imported and simulated, `registered=5`, no WARN/exception.
- The campaign numbers below predate the season factor; G6 reruns S1-S4 on the final matrix.

## Campaign results (2026-11-28)

Run on Paper 26.3 with JDK 25, fresh flat worlds, the config above, a restart between runs and no `/reload`. The jars came from `*/build/libs`; `online-mode=true` and a valid flat `generator-settings` kept `latest.log` free of server warnings.

| Run | Evidence |
|---|---|
| S1 | 80 oak planks across six chunks at x=3000, imported, restarted and `simulate 20`. The six sampled chunks all read `0.192008` damage and no block broke. |
| S2 | One plank. Damage after `simulate 8` calls 1..14: `0.0768`, `0.1536`, `0.2304`, `0.3072`, ... `0.9985`, then `-1.0` on call 14. The hotspot opened on the 0.25 crossing with `needed=4`, four signals spawned, `RACHADURA` appeared, `broken=1` and `damage=-1`. |
| S3 | 117-block wall, `simulate 3` (`0.0288` damage), 44 blocks replaced with air and one with stone, `resync 32`: `restored=1 pruned=44`, restored block at `0.0`, pruned block at `-1.0`. |
| S4 | Hollow 13x9x3 oak wall, 274 blocks, `simulate 22` then `11`: damage `0.2112` then `0.3168`, hotspot `needed=11`, eight signals (the inside network at z=11; the outside warnings used z=11 and z=9), `cracks=0` and no break. |

The S2 row above assumed a 0.15 rate, which reaches level 10 in ten calls. The shipped plains wood rate is 0.8 and the decorative protection is 0.15, so a plank takes `0.08 * 0.8 * 0.15 = 0.0096` per hit; level 10 arrives on call 12 and rupture on call 14. The mechanics in the row (hotspot, signals, crack, one break, `damage=-1`) all passed.

S4's outside warnings use any solid face of the wall, so they can land on z=9 or z=13; only the inside network signals are guaranteed to be on the mid-Z plane. The final run had both z=11 and z=9 warnings.

No player joined, so the overlay itself was not inspected; `CrackNetworkTest` covers the 4-connected geometry that the overlay draws.

## Campaign results (2026-11-29, seasons)

Re-run on Paper 26.3 with FionaSeasons (Spring 0.90 factor). S1/S2/S4 passed with the expected scaled numbers; S3 passed `restored=1 pruned=44`.

| Run | Evidence |
|---|---|
| S1 | 80 planks, 6 chunks, 20 sweeps: `0.1728144`, registered 80, broken 0 |
| S2 | one plank: hotspot `needed=4`, 4 signals, `RACHADURA`, rupture call 15, `-1.0` |
| S3 | 117 wall: `restored=1 pruned=44`, restored `0.0`, pruned `-1.0` |
| S4 | 274 wall: `0.190087` then `0.285134`, `needed=11`, 8 signals, cracks 0 |

## Alignment

`docs/plans/decay.md`, `docs/decisions/0003-crack-model.md` and `0004-clay-repair.md` must match the shipped config names and behavior.

---

[← Back to plans](index.md)
