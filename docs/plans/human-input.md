---
title: "Plan: human input session"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-29"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: human input session (G7)

## Goal

Validate the player-facing paths that a server fixture cannot cover. A real
26.3 client joins a local Paper 26.3 test server; the operator reads the logs and
the player reports action-bar/visual results.

## Server

- Paper 26.3, the six plugin jars, flat plains test world.
- `online-mode=false`, `allow-flight=true`, player OP.
- Fauna: `k: 0`, death off.
- Seasons: Spring, 28 days.
- Test pen, mature wheat farm, water, composter, and a small decay wall.
- Stop the server after the session and keep `server.log`, `events.log` and
  `decay-state.yml` as evidence.

## Checklist

| # | Action | Expected |
|---|---|---|
| 1 | Feed two pigs with wheat, wait | love, one breed, one baby, pair vigor debited once |
| 2 | Feed a pig that is not hungry | `Not hungry.` action bar, no item consumed |
| 3 | Feed with an empty hand | no Fauna message |
| 4 | Milk a weak cow (vigor < 0.30) | `Weak cow: no milk.`, no milk |
| 5 | Milk a normal cow | vanilla milk works |
| 6 | Shear a weak sheep | `Weak sheep: not enough wool.`, no wool |
| 7 | Shear a normal sheep | wool + `wool_bonus` if vigor allows |
| 8 | Kill a managed animal | Fauna drops, `slaughter` event |
| 9 | Grow/harvest wheat | growth filtered, harvest bonus |
| 10 | Grow a sapling | tree accepted/blocked by density |
| 11 | `/fauna`, `/flora`, `/sprout`, `/decay`, `/seasons`, `/fiona` | status lines, no errors |
| 12 | Run a decay import/simulate | hotspot/crack behavior |
| 13 | Test a non-admin player on `/decay import` | permission denial |
| 14 | Take a managed pig to the Nether and run `fauna fastforward 1` | counted, state has both worlds |

## Evidence

- `latest.log`, `plugins/FionaFauna/events.log`, `plugins/FionaDecay/decay-state.yml`.
- Player notes for every visual/action-bar result.
- Any FAIL becomes a new short branch and PR; repeat that item.

## After the session

- G8 release only if every item is PASS or an accepted, documented gap.
- The bot 26.3 port stays deferred (ADR 0008).

---

[← Back to plans](index.md)
