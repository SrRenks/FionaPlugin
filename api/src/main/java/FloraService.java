import org.bukkit.World;

/** Read-only food signal exposed by the flora plugin. */
public interface FloraService {
    /**
     * 0..1 coverage of mature crops near a block position.
     * The radius is in blocks and is clamped by the implementation.
     */
    double foodAvailability(World world, int x, int y, int z, double radius);
}
