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
| `/decay import`, `/decay simulate` | admin tools, permission `fiona.decay.admin` |

## Permissions

- `fiona.decay.admin`: import, simulate, classify and damage inspection.

---

[← Back to docs index](index.md)
