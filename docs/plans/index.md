---
title: "Autonomous plan sequence"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "monthly"
---
<!-- type: reference -->

# Autonomous plan sequence

Each plugin gets one plan and one implementation pass, in this order:

1. [Core](core.md)
2. [Fauna](fauna.md)
3. [Flora](flora.md)
4. [Sprout](sprout.md)
5. [Decay](decay.md)

A plan lists scope, ordered tasks and acceptance checks. Work lands through a branch and a PR; the next plan starts only after the previous build and tests are green.

---

[← Back to docs index](../index.md)
