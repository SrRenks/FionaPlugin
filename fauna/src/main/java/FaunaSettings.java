import org.bukkit.configuration.file.FileConfiguration;

/** Config snapshot read once at enable; treated as immutable afterwards. */
final class FaunaSettings {
    long daySeconds;
    long dayMillis;
    long respawnMs;
    int k;
    int maxCatchDays;
    int catchupPerTick;
    int penMax;
    int maxPerChunk;
    int maxPerWorld;
    int maxPerPairPerDay;
    int maxPerChunkPerDay;
    boolean deathEnabled;
    boolean waterLineOfSight;
    boolean requiresFat;
    double deathDamage;
    double penBreedChance;
    double minFat;
    double costFat;
    double waterRadius;
    long waterTtlMs;

    private FaunaSettings() {
    }

    static FaunaSettings from(FileConfiguration cfg) {
        FaunaSettings s = new FaunaSettings();
        s.daySeconds = Math.max(1, cfg.getLong("day-seconds", 20));
        s.dayMillis = s.daySeconds * 1000L;
        s.respawnMs = cfg.getLong("respawn-seconds", 90) * 1000L;
        s.k = cfg.getInt("k", 20);
        s.maxCatchDays = cfg.getInt("catchup.max-days", 30);
        s.catchupPerTick = cfg.getInt("catchup.per-tick", 50);
        s.penMax = cfg.getInt("pen.max-animals", 12);
        s.maxPerChunk = cfg.getInt("spawn.max-per-chunk", 8);
        s.maxPerWorld = cfg.getInt("spawn.max-per-world", 80);
        s.maxPerPairPerDay = cfg.getInt("breeding.max-per-pair-per-day", 1);
        s.maxPerChunkPerDay = cfg.getInt("breeding.max-per-chunk-per-day", 4);
        s.deathEnabled = cfg.getBoolean("death.enabled", false);
        s.deathDamage = cfg.getDouble("death.damage", 4.0);
        s.penBreedChance = cfg.getDouble("pen.breed-chance", 0.04);
        s.requiresFat = cfg.getBoolean("breeding.requires-fat", true);
        s.minFat = cfg.getDouble("breeding.min-vigor", cfg.getDouble("breeding.min-fat", 0.5));
        s.costFat = cfg.getDouble("breeding.cost-vigor", cfg.getDouble("breeding.cost-fat", 0.3));
        s.waterRadius = cfg.getDouble("water.radius", 8);
        s.waterTtlMs = Math.max(1000, cfg.getLong("water.interval-seconds", 60) * 1000L);
        s.waterLineOfSight = cfg.getBoolean("water.line-of-sight", false);
        return s;
    }
}
