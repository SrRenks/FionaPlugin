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
        if (inside && network(world, hotspot, rng)) return true;
        return inside ? inside(world, hotspot, rng) : outside(world, hotspot, rng);
    }

    /** Signal positions follow the tessellated network when the wall plane fits. */
    private static boolean network(World world, Hotspot hotspot, Random rng) {
        int z = (hotspot.minZ + hotspot.maxZ) / 2;
        int start = rng.nextInt(hotspot.network.size());
        for (int i = 0; i < hotspot.network.size(); i++) {
            CrackNetwork.Cell cell = hotspot.network.get((start + i) % hotspot.network.size());
            int x = hotspot.minX + cell.x(), y = hotspot.minY + cell.y();
            Block air = world.getBlockAt(x, y, z);
            if (!air.getType().isAir() || hotspot.signals().containsKey(Hotspot.key(x, y, z))) continue;
            if (place(air, hotspot, x, y, z, rng)) return true;
        }
        return false;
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
        java.util.List<Long> keys = new java.util.ArrayList<>(hotspot.cluster.blocks.keySet());
        if (keys.isEmpty()) return false;
        int start = rng.nextInt(keys.size());
        for (int i = 0; i < keys.size(); i++) {
            long key = keys.get((start + i) % keys.size());
            int[] p = HouseClassifier.unkey(key);
            for (BlockFace f : SIDES) {
                int x = p[0] + f.getModX(), y = p[1] + f.getModY(), z = p[2] + f.getModZ();
                if (hotspot.signals().containsKey(Hotspot.key(x, y, z))) continue;
                Block air = world.getBlockAt(x, y, z);
                if (!air.getType().isAir()) continue;
                if (place(air, hotspot, x, y, z, rng)) return true;
            }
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
