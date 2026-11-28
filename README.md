# FionaSprout

Forest regrowth module of the Fiona ecosystem for Paper 26.3. It depends on [FionaCore](https://github.com/FionaPlugin/FionaCore).

## Mechanics

- saplings grow with a chance per biome from `sprout.yml`;
- weak biomes delay growth;
- saplings in forbidden biomes do not grow.

## Install

1. Copy `FionaCore.jar` and `FionaSprout.jar` to `plugins/`.
2. Start the server and edit `plugins/FionaSprout/config.yml`.

## Command

`/sprout stats` shows attempts and allowed.

## Build

```bash
gradle build
```

## Tests

```bash
cd src/test/java && javac -d /tmp/sp SproutModuleTest.java && java -cp /tmp/sp SproutModuleTest
```

## License

MIT. See [LICENSE](LICENSE).
