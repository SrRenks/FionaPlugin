import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.MultipleFacing;

import java.util.List;
import java.util.Random;

/**
 * Places one hotspot signal (vine or cobweb) inside or outside the structure.
 * A signal is always on a surface of the structure, never in the open world.
 */
public final class HotspotSpawner {
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
    private static final BlockFace[] OPPOSITE = {BlockFace.SOUTH, BlockFace.NORTH, BlockFace.WEST, BlockFace.EAST};

    private HotspotSpawner() {
    }

    /** Attempts to place one signal; false when no valid surface is free. */
    public static boolean spawn(World world, Hotspot hotspot, boolean inside, Random rng) {
        return inside ? inside(world, hotspot, rng) : outside(world, hotspot, rng);
    }

    private static boolean inside(World world, Hotspot hotspot, Random rng) {
        HouseClassifier.Grid grid = (x, y, z) -> world.getBlockAt(x, y, z).getType().isSolid();
        List<int[]> cells = HouseClassifier.interiorCells(grid, hotspot.minX, hotspot.minY, hotspot.minZ,
                hotspot.maxX, hotspot.maxY, hotspot.maxZ);
        if (cells.isEmpty()) return false;
        int start = rng.nextInt(cells.size());
        for (int i = 0; i < cells.size(); i++) {
            int[] p = cells.get((start + i) % cells.size());
            if (hotspot.signals().containsKey(Hotspot.key(p[0], p[1], p[2]))) continue;
            Block air = world.getBlockAt(p[0], p[1], p[2]);
            if (!air.getType().isAir()) continue;
            if (place(air, hotspot, p[0], p[1], p[2], rng)) return true;
        }
        return false;
    }

    private static boolean outside(World world, Hotspot hotspot, Random rng) {
        int x0 = hotspot.minX - 1, y0 = hotspot.minY - 1, z0 = hotspot.minZ - 1;
        int x1 = hotspot.maxX + 1, y1 = hotspot.maxY + 1, z1 = hotspot.maxZ + 1;
        int tries = 0;
        while (tries++ < 256) {
            int x = x0 + rng.nextInt(x1 - x0 + 1);
            int y = y0 + rng.nextInt(y1 - y0 + 1);
            int z = z0 + rng.nextInt(z1 - z0 + 1);
            if (hotspot.signals().containsKey(Hotspot.key(x, y, z))) continue;
            Block air = world.getBlockAt(x, y, z);
            if (!air.getType().isAir()) continue;
            if (place(air, hotspot, x, y, z, rng)) return true;
        }
        return false;
    }

    private static boolean place(Block air, Hotspot hotspot, int x, int y, int z, Random rng) {
        for (int i = 0; i < 4; i++) {
            BlockFace f = SIDES[(rng.nextInt(4) + i) % 4];
            Block support = air.getRelative(f);
            if (!support.getType().isSolid()) continue;
            if (rng.nextInt(3) == 0) {
                air.setType(Material.COBWEB, false);
                hotspot.addSignal(x, y, z, 1);
                return true;
            }
            MultipleFacing vine = (MultipleFacing) Material.VINE.createBlockData();
            vine.setFace(f, true);
            air.setBlockData(vine, false);
            hotspot.addSignal(x, y, z, 0);
            return true;
        }
        return false;
    }
}
