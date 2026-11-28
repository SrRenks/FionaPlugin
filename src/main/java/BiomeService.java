import org.bukkit.block.Biome;

/** Core API consumed by the modules (never the other way around). */
public interface BiomeService {
    boolean loaded(String domain);

    /** Aptitude 0..n of a species in the biome; domain: fauna|flora|sprout. */
    float aptitude(String domain, Biome biome, String speciesKey, String variant);

    /** 0 wood, 1 metal, 2 organic, 3 stone. */
    float decay(Biome biome, int material);
}
