# Two-bot breeding harness

The harness starts two mineflayer clients (`BreederA`, `BreederB`) and feeds the
same pigs. It is the field check for the Fauna acceptance rule: two players can
feed and breed the same pair without a duplicate event.

## Server fixture

- Paper 26.3, `online-mode=false`, `allow-flight=true`.
- `plugins/FionaCore.jar` and `plugins/FionaFauna.jar` from `*/build/libs`.
- `k: 0` so natural spawns do not interfere; two pigs near spawn.
- For a 1.21.4 client, the server also needs ViaVersion and ViaBackwards (or
  ViaProxy in front of it). The movement thresholds used by the test server are
  `moved-wrongly-threshold` and `moved-too-quickly-multiplier` in `spigot.yml`.

## Run

```sh
NODE_PATH=/path/to/mcbench/node_modules \
  PORT=25570 VERSION=1.21.4 node tools/fauna/two-bot-breed.js
```

On the server console:

```text
give BreederA carrot 16
give BreederB carrot 16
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

The harness is committed so the next attempt does not rebuild it. It needs a
26.3-capable client or a ViaBackwards fix. Until then the manual two-player check
is the fallback and the acceptance stays pending.
