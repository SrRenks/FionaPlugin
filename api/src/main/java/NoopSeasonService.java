import org.bukkit.World;

/** Default season service: no seasons until the sixth plugin registers one. */
public final class NoopSeasonService implements SeasonService {
    @Override
    public Season season(World world) {
        return Season.NONE;
    }
}
