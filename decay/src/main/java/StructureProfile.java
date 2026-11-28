/**
 * Classifies a player-built cluster from measured variables instead of a single
 * enclosure test. A courtyard house still scores as a house through utility; a
 * tall non-dense monument scores through size and decoration.
 */
public final class StructureProfile {
    public enum Kind { JUNK, HOUSE, MONUMENT, DECORATION, REDSTONE }

    /** Measured variables for one cluster. */
    public record Vars(int volume, int bboxVolume, int interior, double roofCoverage,
                       int utility, int redstone, int decorative) {
        public double density() {
            return bboxVolume <= 0 ? 0 : Math.min(1.0, (double) volume / bboxVolume);
        }
    }

    private StructureProfile() {
    }

    public static double shelter(Vars v) {
        double closed = v.interior() > 0 ? 1.0 : 0.0;
        double roof = Math.max(0.0, Math.min(1.0, v.roofCoverage()));
        double use = Math.min(1.0, v.utility() / 2.0);
        return 0.4 * closed + 0.3 * roof + 0.3 * use;
    }

    public static double temple(Vars v) {
        double big = v.volume() >= 64 ? 1.0 : 0.0;
        double deco = Math.min(1.0, v.decorative() / 8.0);
        double noUse = v.utility() == 0 ? 1.0 : 0.0;
        return 0.5 * big + 0.3 * deco + 0.2 * noUse;
    }

    public static Kind classify(Vars v) {
        if (v.redstone() > 0) return Kind.REDSTONE;
        if (v.volume() < 8 && v.utility() == 0 && v.interior() == 0) return Kind.JUNK;
        double shelter = shelter(v);
        double temple = temple(v);
        if (shelter >= 0.6) return Kind.HOUSE;
        if (temple >= 0.6) return Kind.MONUMENT;
        return Kind.DECORATION;
    }

    /** Lower is slower: per-kind damage multiplier (1.0 = base rate). */
    public static double multiplier(Kind kind) {
        return switch (kind) {
            case JUNK -> 2.0;
            case HOUSE -> 0.30;
            case MONUMENT -> 0.05;
            case DECORATION -> 0.15;
            case REDSTONE -> 0.0;
        };
    }
}
