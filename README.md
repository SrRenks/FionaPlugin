# FionaDecay

Decay module of the Fiona ecosystem for Paper 26.3. It depends on [FionaCore](https://github.com/FionaPlugin/FionaCore).

## Mechanics

- blocks placed by players accumulate damage according to the biome climate;
- wood, metal, organic and stone have different rates in `decay.yml`;
- the block breaks when accumulated damage reaches 1.0;
- only blocks inside loaded chunks are processed.

## Install

1. Copy `FionaCore.jar` and `FionaDecay.jar` to `plugins/`.
2. Start the server and edit `plugins/FionaDecay/config.yml`.

## Command

`/decay stats` shows registered and broken counts.

## Build

```bash
gradle build
```

## Tests

```bash
cd src/test/java && javac -d /tmp/dc DecayModuleTest.java && java -cp /tmp/dc DecayModuleTest
```

## License

MIT. See [LICENSE](LICENSE).
