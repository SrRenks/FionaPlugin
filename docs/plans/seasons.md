---
title: "Plan: FionaSeasons"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-29"
review_cycle: "monthly"
---
<!-- type: reference -->

# Plan: FionaSeasons

## Scope

Four-season game-day calendar and default effects on Flora, Fauna and Decay.

## Model

- Spring, Summer, Autumn, Winter.
- `seasons.days-per-season`: 28 by default; a year is 112 in-game days.
- `seasons.start`: Spring by default.
- One calendar for all worlds; the API accepts a world for future offsets.
- The calendar is derived from the persisted `ServerClock`; no separate date
  file is needed.

## Effects

| Season | Growth | Breeding | Decay |
|---|---|---|---|
| Spring | 1.10 | 1.10 | 0.90 |
| Summer | 1.00 | 1.00 | 1.00 |
| Autumn | 0.80 | 0.90 | 1.10 |
| Winter | 0.40 | 0.70 | 0.80 |

## Status

- Done: `SeasonCalendar`, `SeasonFactors`, config and tests.
- Done: seasons plugin/service, `/seasons`, core no-op fallback at low priority.
- Done: Flora growth, Fauna breeding, Sprout growth and Decay rate receive the
  season factor.
- Done: runtime smoke proves `season=SPRING` overrides the no-op.
- Future: real-world dates, transition days and per-world offsets.

## Acceptance

- `SeasonCalendarTest` and `SeasonFactorsTest` pass.
- `/fiona status` reports a real season when FionaSeasons is installed.
- Removing FionaSeasons leaves the no-op working.
- The runtime smoke and both Paper API builds are green.
