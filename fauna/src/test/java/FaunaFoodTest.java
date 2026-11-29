import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/** Species-specific breeding food. */
public final class FaunaFoodTest {
    static int pass = 0, fail = 0;
    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }
    public static void main(String[] args) {
        check("pig carrot", FaunaFood.accepts(EntityType.PIG, Material.CARROT));
        check("pig potato", FaunaFood.accepts(EntityType.PIG, Material.POTATO));
        check("pig beetroot", FaunaFood.accepts(EntityType.PIG, Material.BEETROOT));
        check("pig wheat no", !FaunaFood.accepts(EntityType.PIG, Material.WHEAT));
        check("cow wheat", FaunaFood.accepts(EntityType.COW, Material.WHEAT));
        check("cow carrot no", !FaunaFood.accepts(EntityType.COW, Material.CARROT));
        check("sheep wheat", FaunaFood.accepts(EntityType.SHEEP, Material.WHEAT));
        check("chicken seeds", FaunaFood.accepts(EntityType.CHICKEN, Material.WHEAT_SEEDS));
        check("chicken wheat no", !FaunaFood.accepts(EntityType.CHICKEN, Material.WHEAT));
        check("horse golden carrot", FaunaFood.accepts(EntityType.HORSE, Material.GOLDEN_CARROT));
        check("hoglin fungus", FaunaFood.accepts(EntityType.HOGLIN, Material.CRIMSON_FUNGUS));
        check("pig air no", !FaunaFood.accepts(EntityType.PIG, Material.AIR));
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
