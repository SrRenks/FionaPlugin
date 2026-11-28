/** Maps the 0..1 debt to the ten visible crack levels and the rupture point. */
public final class CrackLevels {
    public static final int MAX = 10;
    public static final int RUPTURE = 11;

    private CrackLevels() {
    }

    /** 0 when clean, 1..10 while cracked; 10 is one step before rupture. */
    public static int level(double damage) {
        if (damage <= 0 || Double.isNaN(damage)) return 0;
        return Math.min(MAX, (int) Math.ceil(damage * MAX - 1e-9));
    }

    public static double damageFor(int level) {
        if (level <= 0) return 0;
        return Math.min(1.0, level / (double) MAX);
    }

    public static boolean ruptures(double damage) {
        return damage >= 1.0;
    }
}
