---
title: "ADR 0002: module boundaries and the api library"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0002: module boundaries and the api library

## Context

Feature plugins need shared contracts: `EcoModule`, `BiomeService`, and later the server clock and season service. Copying interfaces per module had already produced duplicated `EcoModule` files.

## Decision

- `api` holds contracts and pure helpers; it depends on Paper API only.
- `core` implements `BiomeService` and publishes services through Bukkit's `ServicesManager`.
- Feature modules depend on `api`, never on `core` or on each other.
- `seasons` will implement `SeasonService` without touching the other modules.

## Consequences

- One definition of each contract, testable without a running server.
- A feature module cannot reach into another feature module.
- Adding a service means adding an interface in `api` and an implementation in `core`; feature services are published by their own plugin and looked up through `FionaServices`.
- The `core` jar carries the compiled `api` classes. Feature jars compile against `api` but do not bundle it; they resolve the classes through the core plugin classloader. CI checks this packaging contract.

---

[← Back to decisions](index.md)
