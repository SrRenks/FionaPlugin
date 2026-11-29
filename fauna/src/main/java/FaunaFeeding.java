/** Distance rule for a managed animal eating from a composter. */
final class FaunaFeeding {
    private FaunaFeeding() {
    }

    /** True when the animal is within 1.5 blocks of the composter centre. */
    static boolean near(int ax, int ay, int az, int px, int py, int pz) {
        double dx = ax + 0.5 - (px + 0.5);
        double dy = ay + 0.5 - (py + 0.5);
        double dz = az + 0.5 - (pz + 0.5);
        return dx * dx + dy * dy + dz * dz <= 2.25;
    }
}
