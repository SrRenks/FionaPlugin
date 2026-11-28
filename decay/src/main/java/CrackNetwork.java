import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Deterministic tessellated crack network: thin 4-connected lines that branch
 * from an origin. Levels fall with distance from the origin and rise per stage.
 */
public final class CrackNetwork {
    public record Cell(int x, int y, int level) {
    }

    private CrackNetwork() {
    }

    public static List<Cell> build(int width, int height, int seed, int stages) {
        Random rng = new Random(seed * 131L + 17);
        Set<Long> seen = new HashSet<>();
        List<int[]> order = new ArrayList<>();
        int cx = width / 2, cy = height / 2;
        order.add(new int[]{cx, cy});
        seen.add(key(cx, cy));
        int arms = 4 + rng.nextInt(3);
        for (int a = 0; a < arms; a++) {
            int x = cx, y = cy;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            int[] dir = dirs[a % 4];
            int length = 5 + rng.nextInt(5);
            for (int step = 0; step < length; step++) {
                if (rng.nextInt(10) < 2) {
                    int t = dir[0];
                    dir[0] = -dir[1];
                    dir[1] = t;
                }
                int nx = x + dir[0], ny = y + dir[1];
                if (nx < 0 || nx >= width || ny < 0 || ny >= height) break;
                if (seen.add(key(nx, ny))) order.add(new int[]{nx, ny});
                x = nx;
                y = ny;
                if (rng.nextInt(10) < 3) {
                    int[] b = {dir[1], dir[0]};
                    int bx = x + b[0], by = y + b[1];
                    if (bx >= 0 && bx < width && by >= 0 && by < height && seen.add(key(bx, by)))
                        order.add(new int[]{bx, by});
                }
            }
        }
        List<Cell> out = new ArrayList<>();
        int maxDist = Math.max(1, Math.max(width, height) / 2);
        for (int[] p : order) {
            double d = Math.hypot(p[0] - cx, p[1] - cy);
            int base = (int) Math.round(1 + (1 - d / maxDist) * 9);
            int level = Math.max(1, Math.min(10, base + stages / 3));
            out.add(new Cell(p[0], p[1], Math.min(10, level)));
        }
        return out;
    }

    private static long key(int x, int y) {
        return ((long) x << 32) | (y & 0xffffffffL);
    }
}
