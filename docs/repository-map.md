---
title: "Repository map"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "quarterly"
---
<!-- type: reference -->

# Repository map

```
FionaPlugin/
├── AGENTS.md
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradlew
├── api/
├── core/
├── fauna/
├── flora/
├── sprout/
├── decay/
├── docs/
│   ├── index.md
│   ├── getting-started.md
│   ├── architecture.md
│   ├── roadmap.md
│   ├── repository-map.md
│   ├── validation-checklist.md
│   └── decisions/
└── .github/workflows/ci.yml
```

| Module | Owns | Build output |
|---|---|---|
| `api` | contracts and pure helpers | library, bundled into `core` |
| `core` | biome data, clock, season stub, `/fiona` | `core/build/libs/core-0.1.0.jar` |
| `fauna` | animal vigor, breeding, spawning, riding | `fauna/build/libs/fauna-0.1.0.jar` |
| `flora` | crop growth, drought, harvest | `flora/build/libs/flora-0.1.0.jar` |
| `sprout` | tree growth filter and density | `sprout/build/libs/sprout-0.1.0.jar` |
| `seasons` | season service | `seasons` | `build/libs/seasons-*.jar` |
| `decay` | structure decay, hotspots, repair | `decay/build/libs/decay-0.1.0.jar` |

`seasons/` is reserved and not created until the sixth plugin exists.

---

[← Back to docs index](index.md)
