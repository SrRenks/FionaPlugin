# FionaFauna

Animal module of the Fiona ecosystem for Paper 26.3. It depends on [FionaCore](https://github.com/FionaPlugin/FionaCore).

## Mechanics

- vigor: energy reserve that sets meat yield, riding stamina and speed;
- satiety and hydration: feed vigor;
- saturation: extra reserve that enables the gallop and is spent first;
- manual and natural breeding, with a vigor cost and a biome/breed gate;
- composter trough: the player fills it, the animal eats one level per meal;
- wild spawn by biome, with the native breed;
- riding: the gallop drains saturation then vigor, and speed follows vigor;
- products: milk and wool blocked at low vigor, wool bonus proportional to vigor.

## Install

1. Copy `FionaCore.jar` and `FionaFauna.jar` to `plugins/`.
2. Start the server and edit `plugins/FionaFauna/config.yml`.

## Commands

| Command | Purpose |
|---|---|
| `/ranch status` | herd summary |
| `/ranch list` | loaded animals |
| `/ranch vigor <0-1>` | sets vigor (test) |
| `/ranch fastforward <days>` | advances days |
| `/ranch trough <x> <y> <z>` | registers a trough |

## Build

```bash
gradle build
```

## Tests

```bash
cd src/test/java && javac -d /tmp/fft FaunaFormulaTest.java && java -cp /tmp/fft FaunaFormulaTest
```

## License

MIT. See [LICENSE](LICENSE).
