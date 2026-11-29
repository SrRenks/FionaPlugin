---
title: "Validation gate"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-29"
review_cycle: "monthly"
---
<!-- type: reference -->

# Validation gate

## Automated matrix (G6)

| Gate | 26.1.2 | 26.3 |
|---|---|---|
| Build | pass | pass |
| Runtime smoke + 6 plugins | pass | pass |
| Deterministic breed (1 event, 1 baby) | pass | pass |
| Decay import/simulate (5 planks) | pass | pass |
| Seasons override (`season=SPRING`) | pass | pass |
| Unit tests (API/Core/Flora/Sprout/Decay/Fauna/Seasons) | pass | pass |

## Campaigns (2026-11-29)

Paper 26.3, flat world, default Spring, six jars. No player joined.

| Run | Result |
|---|---|
| Decay S1 | 80 planks / 6 chunks, 20 sweeps: damage `0.1728144`, registered 80, broken 0 |
| Decay S2 | one plank: hotspot `needed=4`, 4 signals, `RACHADURA`, rupture call 15, damage `-1.0` |
| Decay S3 | 117 wall: resync `restored=1 pruned=44`, restored `0.0`, pruned `-1.0` |
| Decay S4 | 274 wall: `0.190087` then `0.285134`, hotspot `needed=11`, 8 signals, cracks 0 |
| Fauna 30d | 6 → 12 animals, avg vigor 0.9967, 79 meals, 6 births, 0 deaths, stock 3 |
| Fauna multiworld | 12 overworld + 1 Nether pig in `state.yml`; Nether pig counted |
| Flora | 444 growth attempts, 59 allowed; configs and stats correct |
| Sprout | 4 trees grown; density blocked 51 attempts; configs correct |
| Cache restart | `biomes=67 species=22` stable; restart breed succeeds |

Decay numbers include the Spring 0.90 factor. The old 2026-11-28 table is the pre-season baseline.

## Known gaps

- Player input (hand-feed, harvest, milk, shear, slaughter, action bar) is the G7 human session.
- The decay crack overlay was not visually inspected without a player; `CrackNetworkTest` covers geometry.
- Fauna pair/chunk caps are unit-tested; the deterministic fixture proves one event, not the cap branch.
- Bot 26.3 is deferred (ADR 0008); the 26.1 lab connects/hand-feeds but feed-to-love is unresolved.
- `fauna fastforward` advances the fauna offset, not the core clock, so the 30-day fauna run stays in Spring. Season progression needs real server days or a future fast-forward API.

## Release gate

Automated release candidate is allowed when:

1. This matrix is green on both Paper API builds.
2. The runtime smokes pass on both servers.
3. The G7 player checklist passes.
4. Docs list the known gaps.

Final release (G8) happens only after G7.

---

[← Back to plans](index.md)
