import java.util.Locale;
import java.util.Set;

/**
 * Decay policy per block. Houses decay structurally (they break and need
 * repair). Standalone decorations only age cosmetically (vines, cracks, no
 * destruction). Redstone contraptions never decay, so circuits cannot break.
 */
public final class DecayPolicy {
    public enum Kind { STRUCTURAL, COSMETIC, NONE }

    /** Names that mark a redstone component, by suffix or exact match. */
    private static final String[] REDSTONE_SUFFIXES = {
            "_BUTTON", "_PRESSURE_PLATE", "_RAIL", "REDSTONE_WIRE", "REDSTONE_TORCH",
            "REDSTONE_WALL_TORCH", "REDSTONE_LAMP", "REPEATER", "COMPARATOR", "PISTON",
            "STICKY_PISTON", "OBSERVER", "HOPPER", "DROPPER", "DISPENSER", "LEVER",
            "TRIPWIRE", "TRIPWIRE_HOOK", "TARGET", "DAYLIGHT_DETECTOR", "NOTE_BLOCK",
            "SCULK_SENSOR", "CALIBRATED_SCULK_SENSOR"
    };
    private static final Set<String> REDSTONE_EXACT = Set.of(
            "REDSTONE_WIRE", "REPEATER", "COMPARATOR", "PISTON", "STICKY_PISTON", "OBSERVER",
            "HOPPER", "DROPPER", "DISPENSER", "LEVER", "TARGET", "DAYLIGHT_DETECTOR",
            "NOTE_BLOCK", "SCULK_SENSOR", "CALIBRATED_SCULK_SENSOR",
            "REDSTONE_TORCH", "REDSTONE_WALL_TORCH", "TRIPWIRE_HOOK", "RAIL");

    private DecayPolicy() {
    }

    /** Masonry redstone: solid building cubes that are not logic; these age like walls. */
    public static boolean isRedstoneMasonry(String materialName) {
        String n = materialName.toUpperCase(Locale.ROOT);
        return n.equals("REDSTONE_BLOCK") || n.equals("REDSTONE_LAMP");
    }

    /** Logic components: one broken piece kills a circuit, so they are protected. */
    public static boolean isRedstoneLogic(String materialName) {
        String n = materialName.toUpperCase(Locale.ROOT);
        if (isRedstoneMasonry(n)) return false;
        if (REDSTONE_EXACT.contains(n)) return true;
        for (String s : REDSTONE_SUFFIXES) {
            if (n.endsWith(s)) return true;
        }
        return false;
    }

    public static boolean isRedstone(String materialName) {
        String n = materialName.toUpperCase(Locale.ROOT);
        if (REDSTONE_EXACT.contains(n)) return true;
        for (String s : REDSTONE_SUFFIXES) {
            if (n.endsWith(s)) return true;
        }
        return false;
    }

    /**
     * classifies a block.
     *
     * @param house    block belongs to a structurally classified house
     * @param redstone block is a redstone component or touches one
     * @param decorativeMode "cosmetic", "normal" or "none" from config
     */
    public static Kind classify(boolean house, boolean redstone, String decorativeMode) {
        if (redstone) return Kind.NONE;
        if (house) return Kind.STRUCTURAL;
        return switch (decorativeMode == null ? "cosmetic" : decorativeMode.toLowerCase(Locale.ROOT)) {
            case "none" -> Kind.NONE;
            case "normal" -> Kind.STRUCTURAL;
            default -> Kind.COSMETIC;
        };
    }
}
