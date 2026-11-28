# FionaFlora

Crop module of the Fiona ecosystem for Paper 26.3. It depends on [FionaCore](https://github.com/FionaPlugin/FionaCore).

## Mechanics

- growth chance per biome from `flora.yml`;
- drought in biomes without water;
- bonemeal with a risk in weak biomes;
- 8x8 cell soil fatigue;
- harvest bonus by aptitude.

## Install

1. Copy `FionaCore.jar` and `FionaFlora.jar` to `plugins/`.
2. Start the server and edit `plugins/FionaFlora/config.yml`.

## Command

`/crop stats` shows attempts, allowed, harvests, bonus and bonemeal.

## Build

```bash
gradle build
```

## License

MIT. See [LICENSE](LICENSE).
