/** Pure forest rules; the listener only provides blocks and events. */
final class SproutRules {
    private SproutRules() {
    }

    static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    static double permit(double baseChance, double apt) {
        return clamp(baseChance) * (0.4 + 0.6 * clamp(apt));
    }

    static double foliage(int logsAndLeaves) {
        return Math.min(1.0, Math.max(0, logsAndLeaves) / 64.0);
    }

    static int radius(int configured) {
        return Math.max(1, configured);
    }
}
