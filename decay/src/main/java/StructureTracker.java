import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Union-find of player-placed blocks. Adjacent placements join one cluster;
 * each cluster keeps its bounding box so the house classifier can run on it.
 */
public final class StructureTracker {
    public static final class Cluster {
        public final int id;
        public final String world;
        public final Map<Long, Boolean> blocks = new LinkedHashMap<>();
        public int minX, minY, minZ, maxX, maxY, maxZ;
        public boolean house;
        public int originalVolume;
        public boolean ruin;
        public boolean wasHouse;
        public double redstoneRatio;
        public double logicShare;
        public StructureProfile.Kind profile;

        Cluster(int id, String world, int x, int y, int z) {
            this.id = id;
            this.world = world;
            this.minX = this.maxX = x;
            this.minY = this.maxY = y;
            this.minZ = this.maxZ = z;
        }

        void grow(int x, int y, int z) {
            minX = Math.min(minX, x); maxX = Math.max(maxX, x);
            minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
        }

        public int volume() { return blocks.size(); }
    }

    private final Map<String, Integer> rootByBlock = new HashMap<>();
    private final Map<Integer, Cluster> clusters = new HashMap<>();
    private int nextId = 1;

    public Cluster add(String world, int x, int y, int z) {
        String key = key(world, x, y, z);
        Integer existing = rootByBlock.get(key);
        if (existing != null) return clusters.get(existing);
        List<Integer> neighbours = new ArrayList<>(6);
        for (int d = 0; d < 6; d++) {
            Integer r = rootByBlock.get(key(world, x + DX[d], y + DY[d], z + DZ[d]));
            if (r != null && !neighbours.contains(r)) neighbours.add(r);
        }
        int root = nextId++;
        Cluster merged = new Cluster(root, world, x, y, z);
        for (int r : neighbours) {
            Cluster c = clusters.remove(r);
            if (c == null) continue;
            for (Long b : c.blocks.keySet()) rootByBlock.put(key(world, HouseClassifier.unkey(b)[0], HouseClassifier.unkey(b)[1], HouseClassifier.unkey(b)[2]), root);
            merged.blocks.putAll(c.blocks);
            merged.minX = Math.min(merged.minX, c.minX); merged.maxX = Math.max(merged.maxX, c.maxX);
            merged.minY = Math.min(merged.minY, c.minY); merged.maxY = Math.max(merged.maxY, c.maxY);
            merged.minZ = Math.min(merged.minZ, c.minZ); merged.maxZ = Math.max(merged.maxZ, c.maxZ);
        }
        merged.blocks.put(HouseClassifier.key(x, y, z), Boolean.TRUE);
        merged.grow(x, y, z);
        rootByBlock.put(key, root);
        clusters.put(root, merged);
        return merged;
    }

    public void remove(String world, int x, int y, int z) {
        String key = key(world, x, y, z);
        Integer root = rootByBlock.remove(key);
        if (root == null) return;
        Cluster c = clusters.get(root);
        if (c != null) c.blocks.remove(HouseClassifier.key(x, y, z));
    }

    public Cluster at(String world, int x, int y, int z) {
        Integer root = rootByBlock.get(key(world, x, y, z));
        return root == null ? null : clusters.get(root);
    }

    private static String key(String world, int x, int y, int z) {
        return (world == null ? "" : world) + ":" + x + ":" + y + ":" + z;
    }

    public int clusterCount() { return clusters.size(); }

    public Map<Integer, Cluster> clusters() { return clusters; }

    private static final int[] DX = {1, -1, 0, 0, 0, 0};
    private static final int[] DY = {0, 0, 1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 0, 0, 1, -1};
}
