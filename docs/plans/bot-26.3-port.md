---
title: "Plan: bot protocol port to 26.3"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-29"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: bot protocol port to 26.3

## Scope

Study whether mineflayer 4.39 can be patched to a 26.3 client. The test target is
Paper 26.3, protocol 777. The 26.1.2 lab remains the current bot environment.

## Spike result (2026-11-29)

A disposable `/tmp` patch aliased the 26.1 protocol data to 26.3 and added 26.3
to the version lists of `minecraft-data`, `minecraft-protocol`, `mineflayer`,
`prismarine-chunk` and `prismarine-physics`. No repository code was changed.

The bot reached the login exchange and the server assigned a UUID, but it never
spawned:

```text
Chunk size is 43 but only 27 was read ; partial packet : {"name":"success", ...}
PartialReadError: Read error for undefined : Unexpected buffer end while reading VarInt
Chunk size is 22 but only 17 was read ; partial packet : {"name":"custom_report_details", ...}
```

The 26.3 login/configuration packets already differ in size and fields from
26.1. The next layers (registry/tags and play packets) would also need the real
26.3 schema.

## Decision

**No-go for a quick patch.** The version aliases are not enough; a real port
needs 26.3 protocol data and packet schemas, not just a version flag. This is a
protocol-data project, not a mineflayer configuration change.

Recommended work if bot automation becomes strategic:

1. Generate or source `minecraft-data/data/pc/26.3` (protocol, registries, blocks,
   items, entities) from a trusted 26.3 dump.
2. Port the login/configuration packets first and prove login/spawn.
3. Add chunk/registry data and test movement, inventory, entity interaction and
   breeding.
4. Keep 26.3 server-side fixtures and the paper smoke as gates meanwhile.

## Current alternative

- 26.1.2 + mineflayer 26.1 for the bot lab (connect, spawn, hand-feed; love still
  unproven).
- 26.3 server-side breeding fixture and runtime smoke for production behavior.
- Manual two-player check for the input layer.

---

[← Back to plans](index.md)
