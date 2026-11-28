---
title: "ADR 0003: crack as a tessellated network with levels"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0003: crack as a tessellated network with levels

## Context

The first crack prototype grew a dense blob; real desiccation cracks form thin lines that separate cells and branch at T and Y junctions. The gameplay needs a readable, branching spread that eventually ruptures blocks.

## Decision

- Each block carries a level from 1 to 10; level 11 ruptures it.
- The network starts at one origin and spreads along one-block lines, with branching and intermediate blocks on diagonal joins.
- Geometry is deterministic per seed; the client-side crack overlay uses one source id per block so many blocks can crack at once.
- Stages reveal more of the network while older blocks gain levels.

## Consequences

- The wall reads as cracked masonry instead of a uniform stain.
- Every cracked block is connected to the network.
- Repair and rupture work per block, with the network as the unit of progression.

---

[← Back to decisions](index.md)
