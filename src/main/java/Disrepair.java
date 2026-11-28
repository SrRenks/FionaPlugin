import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.MultipleFacing;

import java.util.List;

/** Adds vines on interior walls and cobwebs in interior corners of a decaying house. */
public final class Disrepair {
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    private Disrepair() {
    }

    /** Places up to maxVines vines and maxCobwebs cobwebs inside the cluster. */
    public static int place(World world, StructureTracker.Cluster c, int maxVines, int maxCobwebs) {
        HouseClassifier.Grid grid = (x, y, z) -> world.getBlockAt(x, y, z).getType().isSolid();
        List<int[]> interior = HouseClassifier.interiorCells(grid, c.minX, c.minY, c.minZ,
                c.maxX, c.maxY, c.maxZ);
        // deterministic scatter: cells spread over the room instead of the first row
        interior.sort(java.util.Comparator.comparingInt(p -> (p[0] * 73 + p[1] * 37 + p[2] * 13) % 97));
        int vines = 0, webs = 0, placed = 0;
        for (int[] p : interior) {
            if (vines >= maxVines && webs >= maxCobwebs) break;
            Block air = world.getBlockAt(p[0], p[1], p[2]);
            if (!air.getType().isAir()) continue;
            if (vines < maxVines && vineFace(world, p) >= 0) {
                BlockFace wallFace = SIDES[vineFace(world, p)];
                MultipleFacing vine = (MultipleFacing) Material.VINE.createBlockData();
                vine.setFace(SIDES[vineFace(world, p)], true);
                air.setBlockData(vine, false);
                vines++;
                placed++;
            } else if (webs < maxCobwebs && corners(world, p) >= 2) {
                air.setType(Material.COBWEB, false);
                webs++;
                placed++;
            }
        }
        return placed;
    }

    /** Vines a structure of this volume earns: proportional, capped. */
    public static int vinesFor(int volume) {
        return Math.max(1, Math.min(20, (int) Math.round(volume / 8.0)));
    }

    /** Cobwebs a structure of this volume earns. */
    public static int websFor(int volume) {
        return Math.max(1, Math.min(10, (int) Math.round(volume / 16.0)));
    }

    /** Removes one vine or cobweb inside the cluster (repair cleanup). */
    public static boolean cleanOne(World world, StructureTracker.Cluster c) {
        HouseClassifier.Grid grid = (x, y, z) -> world.getBlockAt(x, y, z).getType().isSolid();
        for (int[] p : HouseClassifier.interiorCells(grid, c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ)) {
            Block b = world.getBlockAt(p[0], p[1], p[2]);
            if (b.getType() == Material.VINE || b.getType() == Material.COBWEB) {
                b.setType(Material.AIR, false);
                return true;
            }
        }
        return false;
    }

    /** Cosmetic wear on a standalone block: one vine or cobweb on an exposed face. */
    public static int cosmetic(World world, Block b, java.util.Random rng) {
        int start = rng.nextInt(4);
        for (int i = 0; i < 4; i++) {
            BlockFace f = SIDES[(start + i) % 4];
            Block air = b.getRelative(f);
            if (!air.getType().isAir()) continue;
            if (rng.nextBoolean()) {
                MultipleFacing vine = (MultipleFacing) Material.VINE.createBlockData();
                for (BlockFace face : SIDES) {
                    if (b.getRelative(face).getType().isSolid()) { vine.setFace(face, true); break; }
                }
                air.setBlockData(vine, false);
            } else {
                air.setType(Material.COBWEB, false);
            }
            return 1;
        }
        return 0;
    }

    /** Index of the side whose neighbour is solid, or -1. */
    private static int vineFace(World world, int[] p) {
        for (int i = 0; i < SIDES.length; i++) {
            BlockFace f = SIDES[i];
            if (world.getBlockAt(p[0] + f.getModX(), p[1] + f.getModY(), p[2] + f.getModZ())
                    .getType().isSolid()) return i;
        }
        return -1;
    }

    private static int corners(World world, int[] p) {
        int solid = 0;
        for (BlockFace f : SIDES) {
            if (world.getBlockAt(p[0] + f.getModX(), p[1] + f.getModY(), p[2] + f.getModZ())
                    .getType().isSolid()) solid++;
        }
        return solid;
    }
}
