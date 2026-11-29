import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-day breeding caps, keyed by ordered pair and by chunk. */
final class FaunaLimits {
    private final int perPair;
    private final int perChunk;
    private final Map<String, Integer> pairs = new HashMap<>();
    private final Map<String, Integer> chunks = new HashMap<>();
    private long day = Long.MIN_VALUE;

    FaunaLimits(int perPair, int perChunk) {
        this.perPair = perPair;
        this.perChunk = perChunk;
    }

    /** Clears the counters when the in-game day changes. */
    void prune(long currentDay) {
        if (day == currentDay) return;
        day = currentDay;
        pairs.clear();
        chunks.clear();
    }

    boolean allowPair(UUID a, UUID b) {
        return perPair <= 0 || pairs.getOrDefault(pairKey(a, b), 0) < perPair;
    }

    boolean allowChunk(String world, int x, int z) {
        return perChunk <= 0 || chunks.getOrDefault(chunkKey(world, x, z), 0) < perChunk;
    }

    void recordPair(UUID a, UUID b) {
        pairs.merge(pairKey(a, b), 1, Integer::sum);
    }

    void recordChunk(String world, int x, int z) {
        chunks.merge(chunkKey(world, x, z), 1, Integer::sum);
    }

    private static String pairKey(UUID a, UUID b) {
        String first = a.toString(), second = b.toString();
        return first.compareTo(second) <= 0 ? first + ':' + second : second + ':' + first;
    }

    private static String chunkKey(String world, int x, int z) {
        return world + ':' + (x >> 4) + ':' + (z >> 4);
    }
}
