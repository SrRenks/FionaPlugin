# Two-bot breeding harness

This directory holds the deterministic server-side check for shared breeding
and an optional two-client harness. The acceptance no longer depends on bots:
the server-side path exercises the same vanilla `EntityBreedEvent` and Fauna
handler. Bots are only useful to cover the client/input layer.

## Server fixture

- Paper 26.3, `online-mode=false`, `allow-flight=true`.
- `plugins/FionaCore.jar`, `plugins/FionaFauna.jar` and `plugins/FionaFlora.jar`
  from `*/build/libs` (Flora provides food 1.0 for a deterministic aptitude).
- `k: 0` so natural spawns do not interfere; two pigs near spawn.
- The server-side check needs no client and no Via.
- The optional client check currently needs a 26.3-capable client; ViaProxy and
  ViaVersion/ViaBackwards with a 1.21.4 client are recorded below.

## Primary check: server side, no bots

The acceptance path is the vanilla breeding AI plus Fauna's `EntityBreedEvent`
handler. It does not need a client:

```sh
SERVER_DIR=/path/to/paper-server ./tools/fauna/breedtest.sh
```

The script runs `fauna fastforward 1` **before** summoning, force-loads the
chunk, plants a 5x5 mature wheat farm, summons two adult pigs, sets vigor 1 and
merges `{InLove:600}` into both. It expects exactly one `breed` line in
`plugins/FionaFauna/events.log`. The farm gives food 1.0 and aptitude 1.0, so the
aptitude roll is deterministic.

The burst matters: with no players, freshly summoned entities are only
AI-active for a short window, and `fastforward` between summon and love leaves
them inactive. Run `fastforward` first.

### What this does not cover

- the player input path (`PlayerInteractEntityEvent`, hand feeding, item use);
- two distinct breeder identities and the action-bar messages;
- love created by real right-click feeding and pathfinding under normal AI;
- Fiona's `breed_blocked` fat/biome/pair-cap paths. Those stay unit-tested
  (`FaunaLimitsTest`, `FaunaForageTest`) or manual.

## Optional bot check: input layer

Use the two clients against Paper **26.1.2** (the mineflayer-supported version).
The script feeds wheat (the item `FaunaProducts.onFeed` accepts) and checks the
same event.

Verified on 26.1.2: both clients log in, spawn, receive wheat and hand-feed.
The vanilla feed-to-love step was not reproduced: `InLove` stayed 0 and no
`breed` fired. Do not use this as the breeding gate until that is fixed.

On the server console:

```text
give BreederA wheat 16
give BreederB wheat 16
fauna vigor 1
```

Expected: one `breed` event in `plugins/FionaFauna/events.log`, one baby, and the
pair vigor reduced once.

## Current blocker (2026-11-28)

- Mineflayer 4.39 has no protocol data for 26.3: `No data available for version 26.3`.
- ViaProxy with a 1.21.4 client logs in and spawns, then Paper kicks both clients
  with `multiplayer.disconnect.invalid_player_movement`.
- ViaVersion 5.12.3 + ViaBackwards 5.12.3 directly on the 26.3 server has the same
  kick, in flat and normal worlds, even with the movement thresholds relaxed.

The optional bot path now targets 26.1.2, not 26.3. It is a lab for the input
layer; the server-side acceptance above and the 26.3 smoke remain the gates.
