import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/** Vanilla breeding foods accepted by each managed species. */
final class FaunaFood {
    private FaunaFood() {
    }

    static boolean accepts(EntityType type, Material item) {
        return switch (type) {
            case PIG -> item == Material.CARROT || item == Material.POTATO || item == Material.BEETROOT;
            case COW, SHEEP -> item == Material.WHEAT;
            case CHICKEN -> item == Material.WHEAT_SEEDS || item == Material.BEETROOT_SEEDS
                    || item == Material.MELON_SEEDS || item == Material.PUMPKIN_SEEDS;
            case RABBIT -> item == Material.CARROT || item == Material.GOLDEN_CARROT
                    || item == Material.DANDELION;
            case HORSE, DONKEY, MULE -> item == Material.GOLDEN_APPLE
                    || item == Material.GOLDEN_CARROT || item == Material.APPLE
                    || item == Material.WHEAT || item == Material.SUGAR
                    || item == Material.HAY_BLOCK;
            case HOGLIN -> item == Material.CRIMSON_FUNGUS;
            default -> false;
        };
    }
}
