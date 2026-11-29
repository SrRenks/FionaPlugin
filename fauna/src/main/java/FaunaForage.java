import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Local foraging signal for one animal. The api services are queried once per
 * chunk and in-game day; every animal in the same chunk reuses the value.
 */
final class FaunaForage {
    static final double RADIUS = 4.0;

    private final FaunaClock clock;
    private final Map<String, Double> food = new HashMap<>();
    private final Map<String, Double> foliage = new HashMap<>();
    private long day = Long.MIN_VALUE;

    FaunaForage(FaunaClock clock) {
        this.clock = clock;
    }

    double food(FaunaAnimal a) {
        if (a.world == null) return 0.0;
        World world = Bukkit.getWorld(a.world);
        if (world == null) return 0.0;
        return foodAt(world, a.bx, a.by, a.bz);
    }

    double foliage(FaunaAnimal a) {
        if (a.world == null) return 0.0;
        World world = Bukkit.getWorld(a.world);
        if (world == null) return 0.0;
        return foliageAt(world, a.bx, a.by, a.bz);
    }

    double foodAt(World world, int x, int y, int z) {
        return cached(food, "f", world, x, y, z, () -> {
            FloraService service = FionaServices.flora();
            return service == null ? 0.0 : service.foodAvailability(world, x, y, z, RADIUS);
        });
    }

    double foliageAt(World world, int x, int y, int z) {
        return cached(foliage, "s", world, x, y, z, () -> {
            SproutService service = FionaServices.sprout();
            return service == null ? 0.0 : service.foliage(world, x, y, z, RADIUS);
        });
    }

    private double cached(Map<String, Double> map, String prefix, World world,
                          int x, int y, int z, java.util.function.DoubleSupplier load) {
        long current = clock.nowDay();
        if (current != day) {
            day = current;
            food.clear();
            foliage.clear();
        }
        String key = prefix + ':' + world.getName() + ':' + (x >> 4) + ':' + (z >> 4);
        Double value = map.get(key);
        if (value != null) return value;
        double computed = Math.max(0.0, Math.min(1.0, load.getAsDouble()));
        map.put(key, computed);
        return computed;
    }

    static boolean grazes(double food, double roll) {
        return clamp(food) >= 0.5 && roll < 0.5;
    }

    static double vigorMultiplier(double foliage) {
        return 0.9 + 0.1 * clamp(foliage);
    }

    static double breedingMultiplier(double food) {
        return 0.9 + 0.1 * clamp(food);
    }

    private static double clamp(double value) {
        if (Double.isNaN(value)) return 0.0;
        return Math.max(0.0, Math.min(1.0, value));
    }
}
