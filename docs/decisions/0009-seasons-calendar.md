---
title: "ADR 0009: four-season game-day calendar"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-29"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0009: four-season game-day calendar

## Context

Fiona needs a season source for Flora, Fauna and Decay. Similar plugins use
different models: RealisticSeasons maps a full year to real-world dates,
AdvancedSeasons exposes `seasonDays` and optional transition days, and
SamsSeasons uses per-season growth/breeding multipliers. Fiona needs a model
that is deterministic, server-side, testable and tied to the persisted
`ServerClock`, not to wall-clock dates.

## Decision

- Four seasons: Spring, Summer, Autumn, Winter.
- One in-game day per clock day; `days-per-season` is configurable, default
  **28**. A year is 112 in-game days.
- The calendar is global; `SeasonService.season(World)` accepts a world for the
  API, but the first implementation uses one calendar for all worlds.
- The season starts at `SPRING` and is derived from the persisted core clock.
- `progress` is the fraction of the current season.
- Default factors:
  - growth: Spring 1.10, Summer 1.00, Autumn 0.80, Winter 0.40;
  - breeding: Spring 1.10, Summer 1.00, Autumn 0.90, Winter 0.70;
  - decay: Spring 0.90, Summer 1.00, Autumn 1.10, Winter 0.80.
- `NoopSeasonService` stays the low-priority fallback; the seasons plugin
  registers the real service at normal priority.

## Consequences

- Seasons are deterministic and compatible with the server clock and 26.x API
  floor.
- The calendar is easy to test without Bukkit (`SeasonCalendar`).
- Real-world dates, transition days and per-world offsets are future options,
  not part of M5.
- The factors are gameplay tuning; they are isolated in `SeasonFactors`.

## References

- [RealisticSeasons calendar](https://wiki.realisticseasons.com/calendar/calendar-system)
- [AdvancedSeasons calendar](https://seasons.advancedplugins.net/features/calendar/gregorian-calendar)
- [SamsSeasons gameplay](https://samscreations.eu/docs/samsseasons/guides/gameplay)

---

[← Back to decisions](index.md)
