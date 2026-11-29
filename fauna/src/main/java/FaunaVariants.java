import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Keyed;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;

/** Biome-native animal variants and their Paper registry lookups. */
final class FaunaVariants {
    private static final TagKey<Biome> TAG_WARM =
            TagKey.create(RegistryKey.BIOME, "minecraft:spawns_warm_variant_farm_animals");
    private static final TagKey<Biome> TAG_COLD =
            TagKey.create(RegistryKey.BIOME, "minecraft:spawns_cold_variant_farm_animals");

    private FaunaVariants() {
    }

    static String nativeVariant(Location loc) {
        Biome biome = loc.getWorld().getBiome(loc);
        Registry<Biome> reg = Bukkit.getRegistry(Biome.class);
        boolean warm = reg.getTagValues(TAG_WARM).contains(biome);
        boolean cold = reg.getTagValues(TAG_COLD).contains(biome);
        if (warm && !cold) return "warm";
        if (cold && !warm) return "cold";
        return "temperate";
    }

    static String variantOf(LivingEntity e) {
        if (e instanceof Pig p) return p.getVariant().getKey().getKey();
        if (e instanceof Cow c) return c.getVariant().getKey().getKey();
        if (e instanceof Chicken ch) return ch.getVariant().getKey().getKey();
        return "temperate";
    }

    static int variantOrder(String v) {
        return switch (v) {
            case "warm" -> 1;
            case "cold" -> 2;
            default -> 0;
        };
    }

    static void applyVariant(Entity e, String key) {
        Key k = Key.key("minecraft", key);
        if (e instanceof Pig p) p.setVariant(p.getVariant().getKey().equals(k) ? p.getVariant() : variantRef(Pig.Variant.class, k));
    }

    private static <T extends Keyed> T variantRef(Class<T> type, Key key) {
        Registry<T> reg = Bukkit.getRegistry(type);
        T v = reg == null ? null : reg.get(key);
        return v;
    }
}
