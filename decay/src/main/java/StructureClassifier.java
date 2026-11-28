/** Block-name classification used by the structure profile. */
public final class StructureClassifier {
    private StructureClassifier() {
    }

    public static boolean isUtility(String name) {
        return name.contains("BED") || name.contains("CHEST") || name.contains("FURNACE")
                || name.contains("BARREL") || name.contains("CRAFTING_TABLE") || name.contains("ANVIL")
                || name.contains("GRINDSTONE") || name.contains("LOOM") || name.contains("SMITHING")
                || name.contains("STONECUTTER") || name.contains("BREWING") || name.contains("CAULDRON")
                || name.contains("COMPOSTER") || name.contains("JUKEBOX") || name.contains("LECTERN")
                || name.contains("ENCHANTING") || name.contains("BEACON") || name.contains("CONDUIT");
    }

    public static boolean isDecorative(String name) {
        return name.contains("FLOWER_POT") || name.endsWith("_BANNER") || name.endsWith("_CARPET")
                || name.endsWith("_SIGN") || name.endsWith("_BUTTON") || name.endsWith("_PRESSURE_PLATE")
                || name.endsWith("_TORCH") || name.endsWith("LANTERN");
    }

}
