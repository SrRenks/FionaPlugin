# Fiona

Minecraft Paper plugin suite for ecology gameplay: fauna, flora, sprout and decay.

## Build

```sh
./gradlew build
```

Requires JDK 25 and Paper API 26.3.

## Modules

- `api` - shared services and contracts
- `core` - plugin runtime, clock, config and commands
- `fauna` - animals, vigor and breeding
- `flora` - crops, drought and harvest
- `sprout` - tree growth and forest density
- `decay` - structure decay, hotspots and repair

## Docs

See [docs/index.md](docs/index.md).

## Supported versions

The build compiles against the lowest supported Paper API (`26.1.2` by default)
and is tested against Paper 26.3 for production. Override the floor with
`-PpaperApi=26.3.build.263-stable` when building the production artifact; CI
builds both and runs a 26.3 runtime smoke.
