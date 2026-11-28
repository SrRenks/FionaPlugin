import org.bukkit.Material;

    /** Debt of a registered block; mutated only during the sweep (main thread). */
final class Strain {
        final String world;
        final int x, y, z;
        final Material material;
        final int kind;
        double damage;
        long lastTick;

        Strain(String world, int x, int y, int z, Material material, int kind) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.material = material;
            this.kind = kind;
        }
    }
