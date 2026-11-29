import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.type.Farmland;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Flora: growth filter by aptitude, harvest multiplier and
 * 8x8 cell fatigue. Everything event-driven, no per-tick sweep.
 */
public final class Flora implements Listener, FloraService {
    private static final double[][] BIOME = {
        // plains, forest, jungle, desert, taiga, swamp, savanna, snowy
        {1.0, 0.9, 0.8, 0.2, 0.4, 0.7, 0.7, 0.3},
    };

    private final JavaPlugin plugin;
    private BiomeService core;
    private final Random rng = new Random();
    private final Map<Long, Integer> fatigue = new HashMap<>();
    private final Map<Long, String> planted = new HashMap<>();
    private long attempts = 0, allowed = 0, harvests = 0, bonusUnits = 0;
    private boolean enabled;
    private int dryLimit = 3;
    private long droughts;
    private final Map<Long, Long> drySince = new HashMap<>();
    private double baseChance = 0.20;

    public Flora(JavaPlugin plugin, BiomeService core) {
        this.plugin = plugin;
        this.core = core;
        this.enabled = plugin.getConfig().getBoolean("crop.enabled", false);
        double configuredChance = plugin.getConfig().getDouble("crop.base-chance", 0.20);
        int configuredDryLimit = plugin.getConfig().getInt("crop.dry-limit", 3);
        this.baseChance = FloraRules.clamp(configuredChance);
        this.dryLimit = Math.max(1, configuredDryLimit);
        if (baseChance != configuredChance || dryLimit != configuredDryLimit) {
            plugin.getLogger().warning("Flora: clamped crop config to base-chance=0..1 and dry-limit>=1");
        }
    }

    public boolean enabled() { return enabled; }

    @Override
    public double foodAvailability(World world, int x, int y, int z, double radius) {
        if (world == null) return 0.0;
        int r = Math.max(1, Math.min(8, (int) Math.round(radius)));
        if (!chunksLoaded(world, x, y, z, r)) return 0.0;
        int mature = 0;
        for (int dx = -r; dx <= r; dx++)
            for (int dy = -r; dy <= r; dy++)
                for (int dz = -r; dz <= r; dz++) {
                    Block block = world.getBlockAt(x + dx, y + dy, z + dz);
                    if (block.getBlockData() instanceof Ageable age && age.getAge() >= age.getMaximumAge()) mature++;
                }
        return Math.min(1.0, mature / 16.0);
    }

    private static boolean chunksLoaded(World world, int x, int y, int z, int r) {
        int minCX = (x - r) >> 4, maxCX = (x + r) >> 4;
        int minCZ = (z - r) >> 4, maxCZ = (z + r) >> 4;
        for (int cx = minCX; cx <= maxCX; cx++)
            for (int cz = minCZ; cz <= maxCZ; cz++)
                if (!world.isChunkLoaded(cx, cz)) return false;
        return true;
    }

    public void register() {
        if (!enabled) return;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getLogger().info("Flora: enabled (base " + baseChance + ")");
    }

    private static long cell(Block b) {
        long cx = Math.floorDiv(b.getX(), 8), cz = Math.floorDiv(b.getZ(), 8);
        return (cx << 32) ^ (cz & 0xffffffffL) ^ ((long) b.getY() << 8);
    }

    private double biomeApt(Block b) {
        String n = b.getBiome().getKey().getKey();
        if (n.contains("plains") || n.contains("meadow")) return 1.0;
        if (n.contains("forest")) return 0.9;
        if (n.contains("jungle")) return 0.8;
        if (n.contains("desert") || n.contains("badlands")) return 0.2;
        if (n.contains("taiga") || n.contains("snow")) return 0.4;
        if (n.contains("swamp")) return 0.7;
        if (n.contains("savanna")) return 0.7;
        return 0.6;
    }

    private boolean soilDry(Block crop) {
        Block below = crop.getRelative(0, -1, 0);
        return below.getBlockData() instanceof Farmland f && f.getMoisture() == 0;
    }

    private double soilApt(Block crop) {
        Block below = crop.getRelative(0, -1, 0);
        if (below.getBlockData() instanceof Farmland f)
            return f.getMoisture() > 0 ? 1.0 : 0.6;
        return 0.6;
    }

    private double lightApt(Block b) {
        int sky = b.getLightFromSky();
        int block = b.getLightFromBlocks();
        return Math.max(sky, block) >= 9 ? 1.0 : 0.5;
    }

    public double apt(Block crop) {
        double biome = core != null && core.loaded("flora")
                ? core.aptitude("flora", crop.getWorld().getBiome(crop.getLocation()),
                    "minecraft:" + crop.getType().getKey().getKey(), "temperate")
                : biomeApt(crop);
        return biome * soilApt(crop) * lightApt(crop);
    }

    @EventHandler
    public void onGrow(BlockGrowEvent e) {
        if (!enabled) return;
        Block b = e.getBlock();
        if (!(b.getBlockData() instanceof Ageable)) return;
        double apt = apt(b);
        double permit = FloraRules.growPermit(baseChance, apt, soilApt(b))
                * FionaServices.seasons().growthFactor(b.getWorld());
        attempts++;
        if (soilDry(b)) {
            long cell = cell(b);
            long day = FionaServices.clock().days();
            long since = drySince.computeIfAbsent(cell, key -> day);
            if (FloraRules.drought(day - since, dryLimit)) {
                b.setType(org.bukkit.Material.AIR, false);
                droughts++;
                drySince.remove(cell);
                plugin.getLogger().info("Crop drought at " + b.getX() + "," + b.getY() + "," + b.getZ()
                        + " after " + (day - since) + " days");
                e.setCancelled(true);
                return;
            }
        } else {
            drySince.remove(cell(b));
        }
        if (rng.nextDouble() > permit) { e.setCancelled(true); return; }
        allowed++;
    }

    private long bonemealAttempts = 0, bonemealBlocked = 0;

    @EventHandler
    public void onBonemeal(org.bukkit.event.block.BlockFertilizeEvent e) {
        if (!enabled) return;
        Block b = e.getBlock();
        if (!(b.getBlockData() instanceof Ageable)) return;
        double apt = apt(b);
        double risk = apt >= 0.8 ? 0.0 : apt >= 0.5 ? 0.10 : 0.40;
        bonemealAttempts++;
        if (risk > 0 && rng.nextDouble() < risk) {
            bonemealBlocked++;
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlant(BlockPlaceEvent e) {
        if (!enabled) return;
        Block b = e.getBlockPlaced();
        if (b.getBlockData() instanceof Ageable) planted.put(cell(b), b.getType().name());
    }

    @EventHandler
    public void onHarvest(BlockBreakEvent e) {
        if (!enabled) return;
        Block b = e.getBlock();
        if (!(b.getBlockData() instanceof Ageable age)) return;
        if (age.getAge() < age.getMaximumAge()) return;
        Player p = e.getPlayer();
        if (p == null) return;
        double apt = apt(b);
        long c = cell(b);
        String type = b.getType().name();
        String prev = planted.get(c);
        int fat = fatigue.getOrDefault(c, 0);
        if (prev != null && !prev.equals(type)) fat = 0;   // rotation resets
        double mult = FloraRules.harvestMultiplier(fat, apt);
        int bonus = FloraRules.bonusUnits(mult, rng.nextDouble());
        harvests++;
        fatigue.put(c, fat + 1);
        planted.put(c, type);
        for (int i = 0; i < bonus; i++) {
            b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), new ItemStack(b.getType()));
            bonusUnits++;
        }
    }

    public String stats() {
        return String.format("attempts=%d allowed=%d (%.0f%%) harvests=%d bonus=%d bonemeal=%d/%d droughts=%d",
                attempts, allowed, allowed * 100.0 / Math.max(1, attempts), harvests, bonusUnits,
                bonemealBlocked, bonemealAttempts, droughts);
    }
}
