import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Detects whether a player-built cluster encloses a roofed interior.
 *
 * The classifier works on a structural grid: decoration blocks (fences, signs,
 * pots, torches) are not structural, so a fence ring can never become a house.
 * Air that reaches the outside of a one-block padded box leaks, and a leaked
 * cluster is not a house.
 */
public final class HouseClassifier {
    /** Structural solidity: true when the block counts as wall, floor or roof. */
    public interface Grid {
        boolean solid(int x, int y, int z);
    }

    /** Interior cells below this count are furniture, not a room. */
    public static final int MIN_INTERIOR = 4;
    /** Roof columns that must be covered for the shell to count as a house. */
    public static final double MIN_ROOF_COVERAGE = 0.8;
    /** Roof blocks may sit above the tracked wall box (built later or by hand). */
    public static final int ROOF_SEARCH = 4;

    private HouseClassifier() {
    }

    /** Interior size and roof coverage measured in one flood fill. */
    public record Metrics(int interior, double roof) {
    }

    public static Metrics measure(Grid grid, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int[] box = {minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + ROOF_SEARCH + 1, maxZ + 1};
        Set<Long> outside = floodOutside(grid, box);
        Set<Long> interior = new HashSet<>();
        for (int x = minX; x <= maxX; x++)
            for (int y = minY; y <= maxY; y++)
                for (int z = minZ; z <= maxZ; z++) {
                    long key = key(x, y, z);
                    if (!grid.solid(x, y, z) && !outside.contains(key)) interior.add(key);
                }
        double roof = interior.isEmpty() ? 0 : roofCoverage(grid, interior, maxY + ROOF_SEARCH);
        return new Metrics(interior.size(), roof);
    }

    /** Enclosed air cells for the given box, as x,y,z triples. */
    public static java.util.List<int[]> interiorCells(Grid grid, int minX, int minY, int minZ,
                                                      int maxX, int maxY, int maxZ) {
        int[] box = {minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + ROOF_SEARCH + 1, maxZ + 1};
        Set<Long> outside = floodOutside(grid, box);
        java.util.List<int[]> cells = new java.util.ArrayList<>();
        for (int x = minX; x <= maxX; x++)
            for (int y = minY; y <= maxY; y++)
                for (int z = minZ; z <= maxZ; z++) {
                    long key = key(x, y, z);
                    if (!grid.solid(x, y, z) && !outside.contains(key)) cells.add(new int[]{x, y, z});
                }
        return cells;
    }

    /** Diagnostic: interior size and roof coverage for the given box. */
    public static String explain(Grid grid, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int[] box = {minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + ROOF_SEARCH + 1, maxZ + 1};
        Set<Long> outside = floodOutside(grid, box);
        Set<Long> interior = new HashSet<>();
        for (int x = minX; x <= maxX; x++)
            for (int y = minY; y <= maxY; y++)
                for (int z = minZ; z <= maxZ; z++) {
                    long key = key(x, y, z);
                    if (!grid.solid(x, y, z) && !outside.contains(key)) interior.add(key);
                }
        double cov = interior.isEmpty() ? 0 : roofCoverage(grid, interior, maxY + ROOF_SEARCH);
        return "interior=" + interior.size() + " roof=" + String.format("%.2f", cov);
    }

    public static boolean isHouse(Grid grid, int minX, int minY, int minZ,
                                  int maxX, int maxY, int maxZ) {
        int[] box = {minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + ROOF_SEARCH + 1, maxZ + 1};
        Set<Long> outside = floodOutside(grid, box);
        Set<Long> interior = new HashSet<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    long key = key(x, y, z);
                    if (!grid.solid(x, y, z) && !outside.contains(key)) interior.add(key);
                }
            }
        }
        if (interior.size() < MIN_INTERIOR) return false;
        return roofCoverage(grid, interior, maxY + ROOF_SEARCH) >= MIN_ROOF_COVERAGE;
    }

    private static Set<Long> floodOutside(Grid grid, int[] box) {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        for (int x = box[0]; x <= box[3]; x++)
            for (int y = box[1]; y <= box[4]; y++)
                for (int z = box[2]; z <= box[5]; z++)
                    if (onBorder(x, y, z, box) && !grid.solid(x, y, z) && seen.add(key(x, y, z)))
                        queue.add(new int[]{x, y, z});
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            for (int d = 0; d < 6; d++) {
                int nx = p[0] + DX[d], ny = p[1] + DY[d], nz = p[2] + DZ[d];
                if (nx < box[0] || nx > box[3] || ny < box[1] || ny > box[4]
                        || nz < box[2] || nz > box[5]) continue;
                if (grid.solid(nx, ny, nz)) continue;
                if (seen.add(key(nx, ny, nz))) queue.add(new int[]{nx, ny, nz});
            }
        }
        return seen;
    }

    private static double roofCoverage(Grid grid, Set<Long> interior, int maxY) {
        int covered = 0;
        for (long key : interior) {
            int[] p = unkey(key);
            for (int y = p[1] + 1; y <= maxY; y++) {
                if (grid.solid(p[0], y, p[2])) {
                    covered++;
                    break;
                }
            }
        }
        return (double) covered / interior.size();
    }

    private static boolean onBorder(int x, int y, int z, int[] b) {
        return x == b[0] || x == b[3] || y == b[1] || y == b[4] || z == b[2] || z == b[5];
    }

    private static final int[] DX = {1, -1, 0, 0, 0, 0};
    private static final int[] DY = {0, 0, 1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 0, 0, 1, -1};

    static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (y & 0xFFF) << 26) | (z & 0x3FFFFFF);
    }

    static int[] unkey(long key) {
        int x = (int) (key >> 38);
        int y = (int) ((key << 26) >> 52);
        int z = (int) ((key << 38) >> 38);
        return new int[]{x, y, z};
    }
}
