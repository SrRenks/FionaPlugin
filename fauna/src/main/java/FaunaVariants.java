import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Keyed;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;

import java.lang.reflect.Method;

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

    private static final ClassValue<Method> VARIANT_METHODS = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            try {
                return type.getMethod("getVariant");
            } catch (NoSuchMethodException ex) {
                return null;
            }
        }
    };

    static String variantOf(LivingEntity e) {
        Method method = VARIANT_METHODS.get(e.getClass());
        if (method == null) return "temperate";
        try {
            Object variant = method.invoke(e);
            return variant instanceof Keyed keyed ? keyed.getKey().getKey() : "temperate";
        } catch (ReflectiveOperationException ex) {
            return "temperate";
        }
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
