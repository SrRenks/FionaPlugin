---
title: "ADR 0004: clay repairs the worst blocks first"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0004: clay repairs the worst blocks first

## Context

A player clicks one block, but a crack spans many blocks at different levels. Repairing only the clicked block lets the worst block keep growing and hides the real state.

## Decision

- Each clay ball heals two levels across the crack.
- Repair targets the highest-level blocks first, regardless of the block clicked.
- Once every reachable block is at the base level, repair acts on the area.
- Untouched blocks keep growing and can restart the crack; the player must confirm the area is clean.

## Consequences

- Repair feels like fighting the crack, not painting blocks.
- The player can be surprised by a hidden residual crack, which is intentional.
- The implementation needs a crack-level structure, not a single damage number.

---

[← Back to decisions](index.md)
