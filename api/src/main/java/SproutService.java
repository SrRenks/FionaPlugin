import org.bukkit.World;

/** Read-only canopy signal exposed by the sprout plugin. */
public interface SproutService {
    /**
     * 0..1 coverage of logs and leaves near a block position.
     * The radius is in blocks and is clamped by the implementation.
     */
    double foliage(World world, int x, int y, int z, double radius);
}
