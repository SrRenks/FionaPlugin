import org.bukkit.World;
import org.bukkit.entity.Player;

/** Chunk helpers shared by the debt queue. */
public final class ChunkDebtQueue {
    private ChunkDebtQueue() {
    }

    public static boolean playersIn(World world, int chunkX, int chunkZ) {
        for (Player player : world.getPlayers()) {
            if ((player.getLocation().getBlockX() >> 4) == chunkX
                    && (player.getLocation().getBlockZ() >> 4) == chunkZ) return true;
        }
        return false;
    }
}
