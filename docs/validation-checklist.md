---
title: "Validation checklist"
status: "Published"
owner: "SrRenks"
last_updated: "2026-11-28"
review_cycle: "quarterly"
---
<!-- type: reference -->

# Validation checklist

- [ ] `./gradlew build` passes with JDK 25.
- [ ] `./gradlew check` runs every main-based test with zero failures.
- [ ] No module imports another feature module.
- [ ] New behaviour has a test or a field check.
- [ ] Docs updated when commands, config or behaviour change.
- [ ] Commit message follows Conventional Commits.
- [ ] No `.ai/`, build output or worlds staged.

---

[← Back to docs index](index.md)
