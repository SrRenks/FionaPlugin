---
title: "Plan: FionaDecay"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: FionaDecay

## Shipped

| Slice | PR | Result |
|---|---|---|
| Chunk debt | #6 | Damage settles from elapsed ServerClock ticks; a bounded queue loads, settles and unloads chunks with tracked blocks; `lastTick` persisted |
| Crack levels | #7 | 0..1 debt maps to levels 1-10, rupture at 1.0; CoreProtect declared as softdepend |
| CoreProtect | #8 | `#decay` removals via reflection; `/decay resync` restores changed blocks at zero damage and prunes air |
| Crack network | #9 | Deterministic 4-connected tessellated lines with branches, levels 1-10, no isolated cell |

Earlier slices: structure profiles (junk, house, monument, decoration, redstone), hotspot persistence, worst-first clay repair, area repair.

## Remaining

1. **Wire the network into the live cluster.** Map `CrackNetwork.Cell` (x, y) to the cluster plane, store it in the hotspot, spawn signals and render the overlay from the network instead of uniform damage.
2. **Hotspot TTL and repetition.** Signals expire after `signal-ttl-seconds`; after a rupture a new hotspot opens on another part of the same cluster.
3. **Entities in ruins.** Item frames, armor stands and paintings decay only in ruins and drop their contents.
4. **Redstone config.** `decay.redstone: protect | ruin-only | decay`; masonry always decays.
5. **Module split.** Registry, sweep, hotspots, repair, persistence and commands as separate classes.
6. **Field tests with fast-forward.** Unloaded-chunk decay, rupture at level 11, resync after rollback, network spread on a 13x9 wall.

## Acceptance for the remaining work

- A base in an unloaded chunk keeps losing damage.
- A 13x9 wall shows a connected, branching network with levels 1-10 and ruptures one block at level 11.
- `/decay resync` restores a rolled-back wall with zero damage.
- `./gradlew :decay:build` and CI stay green.

---

[← Back to plans](index.md)

## Known gaps (audit)

- `CrackLevels` is not used by the overlay yet; the renderer still reads raw debt.
- `disable()` does not cancel every scheduled task (dirty flush, save loop, piston reset).
- `crackCleared`, `damageAt`, `classifyAt` and load classification still assume the first world.
- `seenSignals` is never pruned when a signal is lost or expires.
- The level scale: rupture is `damage >= 1.0`, which `CrackLevels.level` reports as 10; the docs should call it level 11 consistently.
- `/decay` without arguments reads `args[0]` before the length check and throws `ArrayIndexOutOfBoundsException`; the bare command should print stats.
- The `core` jar does not bundle the `api` classes, so the feature jars cannot load on a clean server even though the docs say `api` is not a plugin to copy.
