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
        s.respawnMs = Math.max(1000, cfg.getLong("respawn-seconds", 90) * 1000L);
        s.k = Math.max(0, cfg.getInt("k", 20));
        s.maxCatchDays = Math.max(1, cfg.getInt("catchup.max-days", 30));
        s.catchupPerTick = Math.max(1, cfg.getInt("catchup.per-tick", 50));
        s.penMax = Math.max(1, cfg.getInt("pen.max-animals", 12));
        s.maxPerChunk = Math.max(0, cfg.getInt("spawn.max-per-chunk", 8));
        s.maxPerWorld = Math.max(0, cfg.getInt("spawn.max-per-world", 80));
        s.maxPerPairPerDay = Math.max(0, cfg.getInt("breeding.max-per-pair-per-day", 1));
        s.maxPerChunkPerDay = Math.max(0, cfg.getInt("breeding.max-per-chunk-per-day", 4));
        s.deathEnabled = cfg.getBoolean("death.enabled", false);
        s.deathDamage = Math.max(0.0, cfg.getDouble("death.damage", 4.0));
        s.penBreedChance = clamp(cfg.getDouble("pen.breed-chance", 0.04));
        s.requiresFat = cfg.getBoolean("breeding.requires-fat", true);
        s.minFat = clamp(cfg.getDouble("breeding.min-vigor", cfg.getDouble("breeding.min-fat", 0.5)));
        s.costFat = clamp(cfg.getDouble("breeding.cost-vigor", cfg.getDouble("breeding.cost-fat", 0.3)));
        s.waterRadius = Math.max(1.0, cfg.getDouble("water.radius", 8));
        s.waterTtlMs = Math.max(1000, cfg.getLong("water.interval-seconds", 60) * 1000L);
        s.waterLineOfSight = cfg.getBoolean("water.line-of-sight", false);
        return s;
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
