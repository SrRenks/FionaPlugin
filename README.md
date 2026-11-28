# FionaCore

Core of the Fiona ecosystem for Paper 26.3. It loads the biome tables and publishes `BiomeService` to the modules.

## What it does

- loads `fauna.yml`, `flora.yml`, `sprout.yml` and `decay.yml` from its own data folder;
- resolves the native breed of each biome from the game tags (`#spawns_warm_variant_farm_animals`, `#spawns_cold_variant_farm_animals`);
- derives an aptitude and decay matrix with a binary cache keyed by the YAML hash;
- publishes `BiomeService` through the `ServicesManager`.

## Install

1. Copy `FionaCore.jar` to `plugins/`.
2. Start the server once to create `plugins/FionaCore/`.
3. Edit the YAML files and restart.

## Build

```bash
gradle build
```

The jar lands in `build/libs/FionaCore-0.1.0.jar`.

## API

```java
BiomeService service = getServer().getServicesManager().load(BiomeService.class);
float aptitude = service.aptitude("fauna", biome, "minecraft:pig", "warm");
float rate = service.decay(biome, 0); // 0 wood, 1 metal, 2 organic, 3 stone
```

## Modules

- [FionaFauna](https://github.com/FionaPlugin/FionaFauna)
- [FionaFlora](https://github.com/FionaPlugin/FionaFlora)
- [FionaSprout](https://github.com/FionaPlugin/FionaSprout)
- [FionaDecay](https://github.com/FionaPlugin/FionaDecay)

## License

MIT. See [LICENSE](LICENSE).
