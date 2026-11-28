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
| 1 | `ChunkDebt` and the chunk queue | `applyStrain`, `processChunkQueue`, `playersIn`, elapsed math |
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
