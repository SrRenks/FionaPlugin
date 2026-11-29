/** Pure crop formulas; kept out of the listener so they are testable. */
final class FloraRules {
    private FloraRules() {
    }

    static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    static double growPermit(double baseChance, double apt, double soilApt) {
        double base = clamp(baseChance);
        return base * (0.4 + 0.6 * clamp(apt)) * clamp(soilApt);
    }

    static double harvestMultiplier(int fatigue, double apt) {
        double penalty = Math.max(0.6, 1.0 - 0.05 * Math.max(0, fatigue - 9));
        return penalty * (1.0 + 0.3 * clamp(apt));
    }

    static int bonusUnits(double multiplier, double roll) {
        double bonus = multiplier - 1.0;
        int units = (int) Math.floor(bonus);
        return units + (roll < (bonus - units) ? 1 : 0);
    }

    static boolean drought(long days, int limit) {
        return days >= Math.max(1, limit);
    }
}
