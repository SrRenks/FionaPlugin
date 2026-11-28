---
title: "ADR 0001: single monorepo for the Fiona suite"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0001: single monorepo for the Fiona suite

## Context

Five small plugins (about 3,600 lines) shared one API and were developed by one owner. Separate repositories required five PRs for every API change, duplicated CI and version skew between the core jar and its consumers.

## Decision

Consolidate into `FionaPlugin` with Gradle modules `api`, `core`, `fauna`, `flora`, `sprout` and `decay`. Preserve each repository's history through `git subtree add`. Releases are tagged per module (`fauna-v0.3.0`).

## Consequences

- Cross-module changes land in one commit and one CI run.
- The old repositories are archived or deleted after the migration is verified.
- Contributors work in one checkout; module boundaries are enforced by Gradle dependencies.

---

[← Back to decisions](index.md)
