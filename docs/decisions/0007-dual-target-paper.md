---
title: "ADR 0007: Paper 26.1.2 API floor, 26.3 production gate"
status: "Accepted"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "yearly"
---
<!-- type: explanation -->

# ADR 0007: Paper 26.1.2 API floor, 26.3 production gate

## Context

The bot stack supports Minecraft 26.1, not 26.3. The plugin targets Paper 26.3.
Compiling against 26.1.2 succeeded, but a 26.1.2-built jar failed on 26.3 with
`NoSuchMethodError: AbstractCow.getVariant()`. The API surface is close, but
runtime compatibility cannot be assumed.

## Decision

- The build compiles against **Paper API 26.1.2** by default (`paperApi` Gradle
  property). It is the lowest supported API and the version used by the bot lab.
- Production and the release gate remain **Paper 26.3**.
- CI builds both APIs and runs a real Paper runtime smoke for both 26.1.2 and
  26.3: startup, plugin enable, `/fiona status`, a summoned cow/pig/chicken and
  `fauna fastforward`.
- Runtime API differences are handled with reflection where signatures moved
  (currently `AbstractCow.getVariant()`); the smoke fails on any
  `NoSuchMethodError`, `NoClassDefFoundError` or scheduler exception.
- The bot client is 26.1 against 26.1.2. It is a test lab, not a production
  runtime claim.

## Evidence (2026-11-28)

- `./gradlew build` against 26.1.2 and `-PpaperApi=26.3.build.263-stable`: both green.
- Runtime smoke on both servers: OK after the variant reflection fix.
- Deterministic breeding fixture (5x5 wheat + FionaFlora): one `breed` on both
  26.1.2 and 26.3.
- Field test with all five plugins on 26.3 and 26.1.2: `/fiona`, `/decay import`
  and `simulate`, `fauna fastforward`, and a Nether animal; no runtime exception.
- 26.1 bots: both clients log in, spawn, receive wheat and hand-feed; `InLove`
  stayed 0 and no `breed` fired. This is a bot interaction limitation, not a
  plugin exception.

## Consequences

- The default build is the more compatible one; the production build is an
  explicit override (`-PpaperApi=26.3.build.263-stable`).
- A 26.3 runtime smoke is mandatory; compile success alone is insufficient.
- The server-side breeding fixture remains the acceptance for breeding logic.
- The 26.1 bot lab is useful for hand-feed/input events, but not yet for the
  vanilla feed-to-love path; that remains manual.

---

[← Back to decisions](index.md)
