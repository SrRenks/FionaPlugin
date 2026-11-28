import org.bukkit.Material;

import java.util.Locale;
import java.util.Set;

/** Material classification and default-decay rules for the registry. */
public final class DecayRegistry {
    public static final int WOOD = 0, METAL = 1, ORGANIC = 2, STONE = 3;

    private static final Set<String> METAL_BLOCKS =
            Set.of("iron_block", "copper_block", "gold_block", "iron_bars");
    private static final Set<String> ORGANIC_BLOCKS = Set.of("hay_block", "melon", "pumpkin");
    private static final String[] WOOD_PREFIXES = {
            "oak_", "spruce_", "birch_", "jungle_", "acacia_", "dark_oak_",
            "mangrove_", "cherry_", "bamboo_", "crimson_", "warped_", "stripped_"
    };
    private static final String[] WOOD_SUFFIXES =
            {"_log", "_planks", "_fence", "_stairs", "_slab", "_door", "_trapdoor", "_sign"};

    private DecayRegistry() {
    }

    /** 0 wood, 1 metal, 2 organic; -1 = does not decay. */
    public static int kindOf(Material material) {
        if (material == null) return -1;
        String n = material.name().toLowerCase(Locale.ROOT);
        if (METAL_BLOCKS.contains(n)) return METAL;
        if (ORGANIC_BLOCKS.contains(n)) return ORGANIC;
        if (n.endsWith("_leaves")) return ORGANIC;
        boolean woodName = false;
        for (String pre : WOOD_PREFIXES) {
            if (n.startsWith(pre)) { woodName = true; break; }
        }
        if (woodName) {
            for (String suffix : WOOD_SUFFIXES) {
                if (n.endsWith(suffix)) return WOOD;
            }
        }
        if (n.contains("stone") || n.contains("bricks") || n.contains("terracotta")
                || n.contains("sandstone") || n.contains("blackstone") || n.contains("basalt")
                || n.contains("deepslate") || n.equals("cobblestone") || n.equals("mossy_cobblestone")) {
            return 3;
        }
        return -1;
    }

    public static boolean decaysByDefault(Material m) {
        if (!m.isSolid()) return false;
        String n = m.name();
        return !(n.contains("CHEST") || n.contains("FURNACE") || n.contains("BARREL")
                || n.contains("SHULKER") || n.contains("HOPPER") || n.contains("DISPENSER")
                || n.contains("DROPPER") || n.contains("CAULDRON") || n.contains("BED")
                || n.contains("BEACON") || n.contains("SPAWNER") || n.contains("COMMAND")
                || n.contains("BARRIER") || n.contains("STRUCTURE") || n.contains("JIGSAW")
                || n.endsWith("_SIGN") || n.endsWith("_BANNER") || n.endsWith("_CARPET")
                || n.contains("FLOWER_POT") || n.endsWith("_BUTTON") || n.endsWith("_PLATE")
                || n.endsWith("_TORCH") || n.endsWith("_LANTERN") || n.endsWith("_CHAIN"));
    }

    public static String key(String world, int x, int y, int z) {
        return world + ':' + x + ':' + y + ':' + z;
    }

    public static boolean touchesRedstone(org.bukkit.block.Block b) {
        return DecayPolicy.isRedstone(b.getType().name());
    }

}
