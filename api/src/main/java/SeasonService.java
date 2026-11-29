import org.bukkit.World;

/** Season source; the core registers a no-op until the seasons plugin exists. */
public interface SeasonService {
    Season season(World world);

    /** 0.0 at the season start, 1.0 at its end. */
    default double progress(World world) {
        return 0.0;
    }

    default boolean enabled() {
        return false;
    }

    /** Growth multiplier for crops; 1.0 when seasons are absent. */
    default double growthFactor(World world) {
        return 1.0;
    }

    /** Breeding aptitude multiplier for animals; 1.0 when seasons are absent. */
    default double breedingFactor(World world) {
        return 1.0;
    }

    /** Decay rate multiplier; 1.0 when seasons are absent. */
    default double decayFactor(World world) {
        return 1.0;
    }
}
