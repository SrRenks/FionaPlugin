---
title: "Plan: FionaDecay"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: FionaDecay

## Scope

Structure decay, hotspots, cracks, repair and integrations.

## Tasks

1. Chunk debt: settle damage from elapsed server ticks and a bounded chunk queue so unloaded chunks still decay.
2. Full crack model: levels 1-10, level 11 ruptures, tessellated branching network, unique source id per block.
3. Hotspot TTL and repeated hotspots after a crack.
4. CoreProtect adapter: `#decay` logging and `/decay resync`.
5. Entities decay only in ruins, dropping their contents.
6. Claims do not stop decay; chests and containers never break.
7. Area repair after the visible crack is cleared.
8. Configurable redstone policy and the long-term ruin decay.
9. Split `DecayModule` into registry, sweep, hotspots, repair, persistence and commands.

## Status

- Done earlier: profiles, hotspot persistence, worst-first clay repair.
- Done now: area repair after the visible crack is cleared.
- Pending: chunk debt, full crack-level model, TTL/repetition, CoreProtect, entities in ruin, redstone config, module split.

## Acceptance

- A base in an unloaded chunk keeps decaying.
- A crack never leaves an isolated block and uses several levels.
- `/decay resync` restores damage to zero after a rollback.
- `./gradlew :decay:build` green.

---

[← Back to plans](index.md)
