---
title: "Plan: decay closeout"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: decay closeout

Two deliverables: split `DecayModule` by responsibility and run the fast-forward field campaign. Each step is a branch and a PR with a green build.

## Split sequence

| Step | Extract | Keeps |
|---|---|---|
| 1 | `DecayRegistry` then `ChunkDebtQueue` | Strain, material classification and `key` extracted; next move the `registered` map (or keep it in the module and expose a registry view) |
| 2 | `HotspotManager` | `advanceHotspots`, signal TTL, ruin entities, particles |
| 3 | `CrackRenderer` | `renderCracks` plus the network overlay |
| 4 | `DecayPersistence` | `saveState`, `loadState`, hotspot serialization |
| 5 | `DecayCommands` | import, simulate, resync, classify, damage, policy |
| 6 | `DecaySweep` + `CrackRepairService` | sweep, break, repair, cascade |

Each step moves fields and methods without behavior change; the old call sites delegate. A step only merges when `./gradlew build` is green.

## Fast-forward campaign

| Scenario | Setup | Evidence |
|---|---|---|
| Unloaded-chunk debt | `/decay import`, `/decay simulate 10`, unload the chunk, simulate again | `damage` keeps falling in the log |
| Levels and rupture | 13x9 wall, `simulate` until hotspot, then to rupture | network log, level 11 removal, `broken` grows |
| Resync | break blocks, place the original material, `/decay resync 32` | `resync restored=N pruned=M`, damage zero |
| Wall network | `/decay import` a 13x9 wall | signal positions follow the network; no isolated crack |

Pass criteria: no exception in the server log, the counters in `/decay` match the scenario, and the world shows a connected branching crack.

## Alignment

`docs/plans/decay.md`, `docs/decisions/0003-crack-model.md` and `0004-clay-repair.md` must match the shipped config names and behavior; remove claims the code no longer supports.

---

[← Back to plans](index.md)

## Fast-forward campaign (field design)

Config for the campaign: `interval-seconds: 1200`, `damage-per-hit: 0.08`, `signal-ttl-seconds: 0`, `chunks-per-sweep: 4`, `house-detection: false`, restart between runs (never `/reload`).

- **S1 unloaded-chunk debt**: import a wall at x=3000 with no player nearby; `simulate 20`; damage on four chunks settles while one stays queued, then the queued one repays its backlog in one hit.
- **S2 levels and rupture**: import one plank, run `simulate 8` ten times and read `/decay damage`; expect ten ascending levels, a hotspot at 0.25 with `needed=4`, four signals, `RACHADURA`, then one break at damage >= 1.0 and `damage = -1`.
- **S3 resync**: import a 13x9 wall, `simulate 3`, replace 45 blocks (one stone), `/decay resync 32`; expect `restored=1 pruned=44` and the restored block at 0.0.
- **S4 wall network**: import a hollow 13x9x3 wall; `simulate 22` then `simulate 11`; every signal sits on the mid-Z plane at a `CrackNetwork.build(13,9,clusterId*131)` cell, `needed=11`, `cracks=0` without a player.

Pass in all scenarios: no exception or WARN in `latest.log`, the counters match the assertions, and the visible crack is connected.

---

[← Back to plans](index.md)
