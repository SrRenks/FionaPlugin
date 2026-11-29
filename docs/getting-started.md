---
title: "Getting started"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "quarterly"
---
<!-- type: tutorial -->

# Getting started

Fiona targets Paper 26.3 and Java 25. The build produces one jar per plugin.

## Prerequisites

- JDK 25 (`JAVA_HOME` pointing to it).
- Paper 26.3 server.
- Gradle wrapper included in the repository.

## Build

```sh
./gradlew build
```

Jars land in `<module>/build/libs/`.

## Install

Copy the jars you want into the server's `plugins/` directory:

- `api` is a library, not a plugin; do not copy it.
- `core` is required by every feature plugin.

## Commands

| Command | Purpose |
|---|---|
| `/fiona status` | ecosystem status |
| `/fauna status` | animals, vigor and pens |
| `/flora stats` | crop attempts and harvests |
| `/sprout` | tree growth stats |
| `/decay` | decay stats |
| `/decay import`, `/decay simulate`, `/decay resync` | admin tools, permission `fiona.decay.admin` |
| `/seasons` | season, progress and days to next season |

## Fauna config

`plugins/FionaFauna/config.yml` accepts the cap keys below, plus the existing vigor, water, spawn and catch-up keys.

| Key | Default | Meaning |
|---|---|---|
| `breeding.max-per-pair-per-day` | 1 | births for the same pair in one day; 0 disables |
| `breeding.max-per-chunk-per-day` | 4 | births in one chunk in one day; 0 disables |
| `spawn.max-per-world` | 80 | managed animals per world before spawning stops |

## Sprout config

`plugins/FionaSprout/config.yml` accepts `sprout.enabled` (true), `sprout.base-chance` (0.15), `sprout.density` (true), `sprout.min-tree-distance` (3) and `sprout.stats-seconds` (0, disabled).

## Seasons config

`plugins/FionaSeasons/config.yml` accepts `seasons.enabled` (true), `seasons.days-per-season` (28) and `seasons.start` (`SPRING`, `SUMMER`, `AUTUMN`, `WINTER`). The calendar is global and follows the core clock.

## Flora config

`plugins/FionaFlora/config.yml` accepts `crop.enabled` (default true), `crop.base-chance` (0.20) and `crop.dry-limit` (3 server days). The values are clamped and a warning is logged when clamped.

## Permissions

- `fiona.decay.admin`: import, simulate, classify and damage inspection.
- Feature commands (`/fauna`, `/flora`, `/sprout`, `/decay`) are open to players; only the decay admin tools are gated.

## Default configs

The core writes `fauna.yml`, `flora.yml`, `sprout.yml` and `decay.yml` into `plugins/FionaCore/` on first boot. Edit those files and restart to change biome rates.

---

[← Back to docs index](index.md)
