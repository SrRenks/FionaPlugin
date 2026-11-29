import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/** Region and string keys shared by spawning, pens and commands. */
final class FaunaPositions {
    static final int REGION = 256;

    private FaunaPositions() {
    }

    static long regionKey(Location l) {
        return (Math.floorDiv(l.getBlockX(), REGION) << 32) ^ (Math.floorDiv(l.getBlockZ(), REGION) & 0xffffffffL);
    }

    static String locKey(Location l) {
        return l.getWorld().getName() + ":" + l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ();
    }

    static Location str2loc(String s) {
        String[] p = s.split(":");
        World w = Bukkit.getWorld(p[0]);
        if (w == null) return null;
        return new Location(w, Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
    }
}
