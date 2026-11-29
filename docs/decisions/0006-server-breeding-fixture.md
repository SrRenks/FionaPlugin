---
title: "ADR 0006: validate shared breeding with a server-side fixture"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0006: validate shared breeding with a server-side fixture

## Context

The Fauna acceptance asked for two players feeding and breeding the same pair.
A two-client test is blocked: mineflayer has no 26.3 protocol and the Via bridges
are kicked with `multiplayer.disconnect.invalid_player_movement`. The blocked
test was hiding the fact that the acceptance target is server-side: two animals
in love must produce one `EntityBreedEvent`, one baby and one debit of the pair.

## Decision

- The deterministic acceptance runs entirely on the Paper server, with no
  client: `fauna fastforward 1` before summoning, a 5x5 mature wheat farm with
  FionaFlora (food 1.0), two adult pigs, `fauna vigor 1`, and
  `/data merge entity ... {InLove:600}` on both.
- Exactly one `{"ev":"breed"}` line and one baby are required. The fixture is
  `tools/fauna/breedtest.sh`.
- The two-client harness stays in `tools/fauna/two-bot-breed.js` as an optional
  input-layer check. It is not a release gate.
- No production test command is added. The fixture uses only vanilla commands;
  `/data` is a test-world tool, not gameplay.

## Consequences

- The acceptance is reproducible on the existing Paper 26.3 fixture and does not
  depend on a bot protocol.
- The fixture does not cover `PlayerInteractEntityEvent`, hand-item consumption,
  two breeder identities, action-bar messages or pathfinding under normal AI.
  Those remain manual or unit-tested.
- The fixture must run the love merge in one burst after summoning; with no
  players, fresh entities leave the AI-active window quickly.
- Fauna's per-pair/chunk caps stay covered by `FaunaLimitsTest`; the fixture's
  vanilla cooldown means it cannot exercise the cap through a second event.

---

[← Back to decisions](index.md)
