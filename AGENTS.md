# Fiona agent guide

## Commands

- Build: `./gradlew build`
- Tests: `./gradlew check` (runs the main-based unit tests)
- Single module: `./gradlew :decay:build`
- Toolchain: JDK 25 (Paper API 26.3 requires 25+). `JAVA_HOME` must point to a JDK 25.

## Layout

- `api/`: shared services and contracts, no plugin bootstrap.
- `core/`: FionaCore plugin, biome service, clock, config, commands.
- `fauna/`, `flora/`, `sprout/`, `decay/`: feature plugins, each with `src/main/java`, `plugin.yml` and tests.
- `docs/`: human documentation, architecture, roadmap, ADRs.
- `seasons/`: reserved for the future sixth plugin; do not create it until needed.

## Conventions

- Java 25 target, UTF-8, default package for plugin classes.
- One module owns one gameplay mechanic. Cross-module access goes through `api`.
- Decay never scans the world: registration is event driven, classification is on demand.
- Keep functions under 60 lines and files under 500 lines; extract before growing.
- English in code, comments, commits and docs.
- Conventional commits: `feat(scope):`, `fix(scope):`, `docs:`, `chore:`.
- Branches: `feat/...`, `fix/...`, `chore/...`; merge through a PR.
- Never commit `.ai/`, build output or server worlds.

## Workflow

1. Read `docs/architecture.md` and the relevant ADRs before changing a module.
2. Write a failing test (main-based tests live in `src/test/java`).
3. Implement, run `./gradlew check`, then `./gradlew build`.
4. Update the docs that the change touches.
5. Commit with a conventional message and open a PR.

## References

- Commands and permissions: `docs/getting-started.md`
- Design: `docs/architecture.md`
- Decisions: `docs/decisions/index.md`
- Roadmap: `docs/roadmap.md`
