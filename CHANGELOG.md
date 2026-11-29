# Changelog

## 1.0.0-rc.1

Release candidate for the Fiona suite. Tagging waits for the G7 human input
session.

### Added

- Core config validation, shipped defaults and `CoreDefaultsTest`.
- Paper 26.1.2 API floor and 26.3 production build; CI matrix and real server
  smoke on both.
- Flora/Sprout default configs, validation and pure rule tests.
- Four-season `FionaSeasons` calendar with configurable 28-day seasons,
  `/seasons` and effects on Flora/Sprout growth, Fauna breeding and Decay rate.
- Fauna multi-world state, deterministic breeding fixture and `FaunaSettings`
  validation.
- Decay world-aware structure keys and season decay factor.

### Fixed

- Species-specific hand feeding; vanilla now consumes the item and sets love.
- Pen animals eat beside the composter within 1.5 blocks instead of climbing it.

### Evidence

- Build 26.1.2 and 26.3 green.
- Runtime smoke with six plugins, deterministic breed and decay import on both.
- Decay S1-S4 with Spring scaling; Fauna 30-day 6 births, 12 animals; Flora/Sprout
  field test; cache restart stable at `biomes=67 species=22`.

### Known gaps

- G7 human input session: hand-feed, action bar, harvest, milk/shear/slaughter.
- Fauna pair/chunk caps are unit-tested; the integrated fixture could not reset
  vanilla love deterministically.
- Crack overlay visual needs a player; geometry is unit-tested.
- Bot 26.3 is deferred (ADR 0008).
