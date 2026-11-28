import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One decaying structure enters a hotspot phase: the plugin spawns special
 * vines and cobwebs (inside and outside) as a warning. Each signal the player
 * removes by hand cancels one warning; when the number of standing signals
 * reaches {@code needed}, the crack starts.
 */
public final class Hotspot {
    public final String world;
    public final int clusterId;
    public final StructureTracker.Cluster cluster;
    public final int minX, minY, minZ, maxX, maxY, maxZ;
    public final int needed;
    public final java.util.List<CrackNetwork.Cell> network;
    private final Map<Long, Integer> signals = new LinkedHashMap<>(); // pos -> 0 vine, 1 cobweb
    private int placed;
    private int removed;
    private boolean cracked;
    private boolean closed;
    private long dormantUntil;
    private boolean entitiesDecayed;
    private int blockedSpawns;

    public Hotspot(String world, StructureTracker.Cluster cluster, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int needed) {
        this(world, cluster, minX, minY, minZ, maxX, maxY, maxZ, needed, 0);
    }

    public Hotspot(String world, StructureTracker.Cluster cluster, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int needed, int seedOffset) {
        this.world = world;
        this.clusterId = cluster.id;
        this.cluster = cluster;
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
        this.needed = Math.max(2, needed);
        this.network = CrackNetwork.build(Math.max(1, maxX - minX + 1), Math.max(1, maxY - minY + 1), clusterId * 131 + seedOffset, 0);
    }

    /** Restores a persisted signal without touching the counters. */
    public void putSignal(int x, int y, int z, int type) {
        signals.put(key(x, y, z), type);
    }

    public void restoreState(int placedCount, int removedCount, boolean isCracked, long dormant) {
        placed = placedCount;
        removed = removedCount;
        cracked = isCracked;
        dormantUntil = dormant;
    }

    public void addSignal(int x, int y, int z, int type) {
        signals.put(key(x, y, z), type);
        placed++;
        blockedSpawns = 0;
    }

    /** Signal removed by a player hand; returns true when it was a known signal. */
    public boolean removeByPlayer(int x, int y, int z) {
        if (signals.remove(key(x, y, z)) == null) return false;
        removed++;
        return true;
    }

    /** Signal vanished without a player break (explosion, water, piston): anti-bypass. */
    public boolean lostWithoutPlayer(int x, int y, int z) {
        return signals.remove(key(x, y, z)) != null;
    }

    public void blockedSpawn() { blockedSpawns++; }

    /** A blocked spot is not a free pass: after three blocks the crack starts anyway. */
    public boolean crackedByBypass() { return blockedSpawns >= 3; }

    public int standing() { return signals.size(); }
    public int placed() { return placed; }
    public int removed() { return removed; }
    public boolean cracked() { return cracked; }
    public void markCracked() { cracked = true; }
    public boolean closed() { return closed; }

    /** Signals cleared: stay quiet for a while before warning again. */
    public void dormantFor(long untilTick) { dormantUntil = untilTick; }
    public void clearDormancy() { dormantUntil = 0; }
    public long dormantUntil() { return dormantUntil; }
    public void rearm() { dormantUntil = 0; }
    public boolean entitiesDecayed() { return entitiesDecayed; }
    public void markEntitiesDecayed() { entitiesDecayed = true; }
    public Map<Long, Integer> signals() { return signals; }

    public String stats() {
        return "hotspot cluster=" + clusterId + " sinais=" + signals.size() + "/" + needed
                + " removidos=" + removed + " colocados=" + placed
                + (cracked ? " RACHADURA" : "");
    }

    static long key(int x, int y, int z) {
        return HouseClassifier.key(x, y, z);
    }
}
