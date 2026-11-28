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
        public final Map<Long, Boolean> blocks = new LinkedHashMap<>();
        public int minX, minY, minZ, maxX, maxY, maxZ;
        public boolean house;
        public int originalVolume;
        public boolean ruin;
        public boolean wasHouse;
        public double redstoneRatio;
        public double logicShare;
        public StructureProfile.Kind profile;

        Cluster(int id, int x, int y, int z) {
            this.id = id;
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

    private final Map<Long, Integer> rootByBlock = new HashMap<>();
    private final Map<Integer, Cluster> clusters = new HashMap<>();
    private int nextId = 1;

    public Cluster add(int x, int y, int z) {
        long key = HouseClassifier.key(x, y, z);
        Integer existing = rootByBlock.get(key);
        if (existing != null) return clusters.get(existing);
        List<Integer> neighbours = new ArrayList<>(6);
        for (int d = 0; d < 6; d++) {
            Integer r = rootByBlock.get(HouseClassifier.key(x + DX[d], y + DY[d], z + DZ[d]));
            if (r != null && !neighbours.contains(r)) neighbours.add(r);
        }
        int root = nextId++;
        Cluster merged = new Cluster(root, x, y, z);
        for (int r : neighbours) {
            Cluster c = clusters.remove(r);
            if (c == null) continue;
            for (Long b : c.blocks.keySet()) rootByBlock.put(b, root);
            merged.blocks.putAll(c.blocks);
            merged.minX = Math.min(merged.minX, c.minX); merged.maxX = Math.max(merged.maxX, c.maxX);
            merged.minY = Math.min(merged.minY, c.minY); merged.maxY = Math.max(merged.maxY, c.maxY);
            merged.minZ = Math.min(merged.minZ, c.minZ); merged.maxZ = Math.max(merged.maxZ, c.maxZ);
        }
        merged.blocks.put(key, Boolean.TRUE);
        merged.grow(x, y, z);
        rootByBlock.put(key, root);
        clusters.put(root, merged);
        return merged;
    }

    public void remove(int x, int y, int z) {
        long key = HouseClassifier.key(x, y, z);
        Integer root = rootByBlock.remove(key);
        if (root == null) return;
        Cluster c = clusters.get(root);
        if (c != null) c.blocks.remove(key);
    }

    public Cluster at(int x, int y, int z) {
        Integer root = rootByBlock.get(HouseClassifier.key(x, y, z));
        return root == null ? null : clusters.get(root);
    }

    public int clusterCount() { return clusters.size(); }

    public Map<Integer, Cluster> clusters() { return clusters; }

    private static final int[] DX = {1, -1, 0, 0, 0, 0};
    private static final int[] DY = {0, 0, 1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 0, 0, 1, -1};
}
