import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Block-name classification and the cluster classifier. It measures a cluster
 * and stores the profile, house flag, redstone ratio and logic share, and it
 * keeps a small dirty queue for clusters moved by pistons.
 */
public final class StructureClassifier {

    /** Collaborators the classifier reads. */
    record Wiring(Server server, StructureTracker structures) {
    }

    private final Server server;
    private final StructureTracker structures;
    private final BooleanSupplier houseDetection;
    private final Consumer<String> log;
    private final Set<String> dirty = new HashSet<>();
    private long maxHouseVolume = 32768L;

    StructureClassifier(Wiring wiring, BooleanSupplier houseDetection, Consumer<String> log) {
        this.server = wiring.server();
        this.structures = wiring.structures();
        this.houseDetection = houseDetection;
        this.log = log;
    }

    void configure(long maxHouseVolume) {
        this.maxHouseVolume = maxHouseVolume;
    }

    public static boolean isUtility(String name) {
        return name.contains("BED") || name.contains("CHEST") || name.contains("FURNACE")
                || name.contains("BARREL") || name.contains("CRAFTING_TABLE") || name.contains("ANVIL")
                || name.contains("GRINDSTONE") || name.contains("LOOM") || name.contains("SMITHING")
                || name.contains("STONECUTTER") || name.contains("BREWING") || name.contains("CAULDRON")
                || name.contains("COMPOSTER") || name.contains("JUKEBOX") || name.contains("LECTERN")
                || name.contains("ENCHANTING") || name.contains("BEACON") || name.contains("CONDUIT");
    }

    public static boolean isDecorative(String name) {
        return name.contains("FLOWER_POT") || name.endsWith("_BANNER") || name.endsWith("_CARPET")
                || name.endsWith("_SIGN") || name.endsWith("_BUTTON") || name.endsWith("_PRESSURE_PLATE")
                || name.endsWith("_TORCH") || name.endsWith("LANTERN");
    }

    /** Measures the cluster and stores its profile and counters. */
    void classify(StructureTracker.Cluster c, World world) {
        if (c.originalVolume <= 0) c.originalVolume = c.volume();
        long bboxVolume = (long) (c.maxX - c.minX + 1) * (c.maxY - c.minY + 1) * (c.maxZ - c.minZ + 1);
        HouseClassifier.Grid grid = (x, y, z) -> structural(world.getBlockAt(x, y, z));
        HouseClassifier.Metrics metrics = HouseClassifier.measure(grid, c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ);
        int utility = 0, redstone = 0, decorative = 0, logic = 0;
        for (Long bk : c.blocks.keySet()) {
            int[] bp = HouseClassifier.unkey(bk);
            Material m = world.getBlockAt(bp[0], bp[1], bp[2]).getType();
            String name = m.name();
            if (isUtility(name)) utility++;
            if (isDecorative(name)) decorative++;
            if (DecayPolicy.isRedstone(name)) redstone++;
            if (DecayPolicy.isRedstoneLogic(name) && m.isSolid()) logic++;
        }
        c.redstoneRatio = c.volume() == 0 ? 0 : (double) redstone / c.volume();
        c.logicShare = c.volume() == 0 ? 0 : (double) logic / c.volume();
        StructureProfile.Vars vars = new StructureProfile.Vars(c.volume(), (int) Math.min(Integer.MAX_VALUE, bboxVolume),
                metrics.interior(), metrics.roof(), utility, redstone, decorative);
        c.profile = bboxVolume > maxHouseVolume ? StructureProfile.Kind.DECORATION : StructureProfile.classify(vars);
        c.house = c.profile == StructureProfile.Kind.HOUSE;
        if (c.house) c.wasHouse = true;
        log.accept("Decay classify " + HouseClassifier.explain(grid, c.minX, c.minY,
                c.minZ, c.maxX, c.maxY, c.maxZ) + " house=" + c.house
                + " sample=" + world.getBlockAt(c.minX, c.minY, c.minZ).getType()
                + "/" + world.getBlockAt((c.minX + c.maxX) / 2, c.minY, (c.minZ + c.maxZ) / 2).getType()
                + "/" + world.getBlockAt((c.minX + c.maxX) / 2, c.maxY + 1, (c.minZ + c.maxZ) / 2).getType()
                + "/" + world.getBlockAt((c.minX + c.maxX) / 2, c.minY - 1, (c.minZ + c.maxZ) / 2).getType());
    }

    /** Reclassifies the cluster after a placement, bounded by volume. */
    void maybeClassify(Block b) {
        if (!houseDetection.getAsBoolean()) return;
        StructureTracker.Cluster c = structures.at(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        if (c == null || c.volume() < 8 || c.volume() % 4 != 0) return;
        classify(c, b.getWorld());
    }

    void markDirty(String world, int clusterId) {
        dirty.add(world + ":" + clusterId);
    }

    /** Reclassifies at most four piston-touched clusters per pass. */
    void flushDirty() {
        int done = 0;
        for (String id : new ArrayList<>(dirty)) {
            if (done++ >= 4) break;
            dirty.remove(id);
            String[] p = id.split(":");
            World w = server.getWorld(p[0]);
            StructureTracker.Cluster c = null;
            for (StructureTracker.Cluster cand : structures.clusters().values()) {
                if (String.valueOf(cand.id).equals(p[1])) { c = cand; break; }
            }
            if (w != null && c != null && houseDetection.getAsBoolean()) classify(c, w);
        }
    }

    /** Decoration blocks do not count as walls, floors or roofs. */
    private static boolean structural(Block b) {
        Material m = b.getType();
        if (!m.isSolid()) return false;
        String n = m.name();
        if (n.endsWith("_FENCE") || n.endsWith("_FENCE_GATE") || n.endsWith("_SIGN")
                || n.endsWith("_WALL_SIGN") || n.endsWith("_HANGING_SIGN") || n.endsWith("_BANNER")
                || n.endsWith("_CARPET") || n.endsWith("_BUTTON") || n.endsWith("_PRESSURE_PLATE")
                || n.endsWith("_TRAPDOOR") || n.contains("FLOWER_POT") || n.endsWith("_TORCH")
                || n.endsWith("LANTERN") || n.endsWith("_CHAIN") || n.equals("CHAIN")) return false;
        return true;
    }
}
