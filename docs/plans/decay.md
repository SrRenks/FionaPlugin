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

- `StructureTracker` keys blocks by `x,y,z` only, so the same coordinates in two worlds share one cluster; fixing that needs a world component in the key.
- Rupture is `damage >= 1.0`; `CrackLevels.RUPTURE` is 11 while `level(1.0)` saturates at 10, so the docs call the breaking step level 11.
