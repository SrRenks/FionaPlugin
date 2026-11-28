import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Decay/weathering of player-built blocks. Only blocks the player places and
 * the "decayable" material list recognises are tracked, never a world scan.
 * Every {@code decay.interval-seconds} a sweep adds
 * {@code damage-per-hit * rate(biome, material)} to each registered block and,
 * when the total reaches 1.0, the block breaks naturally and leaves the registry.
 */
public final class DecayModule implements EcoModule, Listener {

    // material ids do BiomeCore.decay: 0 wood, 1 metal, 2 organic (3 stone
    // existe na API, mas nenhum material desta lista cai em stone).
    private static final int WOOD = 0, METAL = 1, ORGANIC = 2;

    /** Metal is an exact name: a wide suffix such as "_slab" would catch copper_slab. */
    private static final Set<String> METAL_BLOCKS =
            Set.of("iron_block", "copper_block", "gold_block", "iron_bars");
    private static final Set<String> ORGANIC_BLOCKS = Set.of("hay_block", "melon", "pumpkin");

    private static final String[] WOOD_PREFIXES = {
            "oak_", "spruce_", "birch_", "jungle_", "acacia_", "dark_oak_",
            "mangrove_", "cherry_", "bamboo_", "crimson_", "warped_", "stripped_"
    };
    private static final String[] WOOD_SUFFIXES =
            {"_log", "_planks", "_fence", "_stairs", "_slab", "_door", "_trapdoor", "_sign"};

    private static final long DEFAULT_INTERVAL_SECONDS = 60L;
    private static final double DEFAULT_DAMAGE_PER_HIT = 0.25;
    /** Guard rail against absurd config: above one day the tick period overflows. */
    private static final long MAX_INTERVAL_SECONDS = 86_400L;

    private final JavaPlugin plugin;
    private final BiomeService core;
    /** String key "world:x:y:z" -> block debt, in placement order. */
    private final Map<String, Strain> registered = new LinkedHashMap<>();

    private BukkitTask task;
    private boolean listening;
    private boolean enabled;
    private long intervalSeconds = DEFAULT_INTERVAL_SECONDS;
    private double damagePerHit = DEFAULT_DAMAGE_PER_HIT;
    private long broken;

    public DecayModule(JavaPlugin plugin, BiomeService core) {
        this.plugin = plugin;
        this.core = core;
    }

    @Override
    public String id() { return "decay"; }

    @Override
    public void enable() {
        if (enabled) return;
        FileConfiguration cfg = plugin.getConfig();
        if (!cfg.getBoolean("decay.enabled", true)) {
            plugin.getLogger().info("Decay: disabled (decay.enabled=false)");
            return;
        }
        long wantInterval = cfg.getLong("decay.interval-seconds", DEFAULT_INTERVAL_SECONDS);
        intervalSeconds = Math.max(1L, Math.min(MAX_INTERVAL_SECONDS, wantInterval));
        if (intervalSeconds != wantInterval) {
            plugin.getLogger().warning("Decay: decay.interval-seconds=" + wantInterval
                    + " fora de [1," + MAX_INTERVAL_SECONDS + "] — usando " + intervalSeconds + "s");
        }
        double wantDamage = cfg.getDouble("decay.damage-per-hit", DEFAULT_DAMAGE_PER_HIT);
        if (Double.isFinite(wantDamage) && wantDamage > 0.0) {
            damagePerHit = wantDamage;
        } else {
            damagePerHit = DEFAULT_DAMAGE_PER_HIT;
            plugin.getLogger().warning("Decay: decay.damage-per-hit=" + wantDamage
                    + " invalid, using " + DEFAULT_DAMAGE_PER_HIT);
        }

        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        listening = true;
        long ticks = intervalSeconds * 20L;
        task = new BukkitRunnable() {
            @Override
            public void run() { sweep(); }
        }.runTaskTimer(plugin, ticks, ticks);
        enabled = true;
        plugin.getLogger().info("Decay: enabled (interval " + intervalSeconds + "s, damage/sweep "
                + damagePerHit + ")");
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (listening) {
            HandlerList.unregisterAll(this);
            listening = false;
        }
        if (enabled) plugin.getLogger().info("Decay: disabled — " + stats());
        enabled = false;
        // Registry and accumulated damage are in memory on purpose: disable/enable
        // in the same JVM resumes where it stopped. A restart resets them.
    }

    /** Registers decayable blocks placed by players; the rest passes through. */
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!enabled) return;
        Block b = e.getBlockPlaced();
        int kind = kindOf(b.getType());
        if (kind < 0) return;
        String world = b.getWorld().getName();
        registered.put(key(world, b.getX(), b.getY(), b.getZ()),
                new Strain(world, b.getX(), b.getY(), b.getZ(), b.getType(), kind));
    }

    /**
     * Uma varredura = um hit. Itera sobre snapshot das chaves porque
     * breakNaturally() fires events that may touch the registry.
     */
    private void sweep() {
        if (registered.isEmpty()) return;
        for (String key : new ArrayList<>(registered.keySet())) {
            Strain s = registered.get(key);
            if (s == null) continue;
            Block b = liveBlock(key, s);
            if (b == null) continue;
            float rate = rateAt(b, s.kind);
            s.damage += damagePerHit * rate;
            if (s.damage >= 1.0) breakNow(key, s, b, rate);
        }
    }

    /** Live block from the registry; pruned when y or material differs, unloaded world just delays. */
    private Block liveBlock(String key, Strain s) {
        World w = plugin.getServer().getWorld(s.world);
        if (w == null) return null;                            // unloaded world: keep the debt
        if (s.y < w.getMinHeight() || s.y >= w.getMaxHeight()) {
            registered.remove(key);
            return null;
        }
        if (!w.isChunkLoaded(s.x >> 4, s.z >> 4)) return null; // chunk unloaded: next sweep
        Block b = w.getBlockAt(s.x, s.y, s.z);
        if (b.getType() != s.material) {                       // quebrado/trocado por fora
            registered.remove(key);
            return null;
        }
        return b;
    }

    /** rate do biome core; negativo/NaN viram 0 (congela em vez de "curar"). */
    private float rateAt(Block b, int kind) {
        float rate = core == null ? 1.0f : core.decay(b.getBiome(), kind);
        return rate > 0.0f ? rate : 0.0f;
    }

    /** Tries to break; if another plugin cancels, keeps the debt capped at 1.0. */
    private void breakNow(String key, Strain s, Block b, float rate) {
        if (!b.breakNaturally()) {
            if (s.damage > 1.0) s.damage = 1.0;   // no infinite debt
            return;
        }
        registered.remove(key);
        broken++;
        plugin.getLogger().info("Decay: quebrou " + key + " (" + s.material
                + ", rate=" + rate + ") — " + stats());
    }

    public String stats() {
        return String.format(Locale.ROOT, "registered=%d broken=%d", registered.size(), broken);
    }

    /** 0 wood, 1 metal, 2 organic; -1 = does not decay. */
    static int kindOf(Material material) {
        if (material == null) return -1;
        String n = material.name().toLowerCase(Locale.ROOT);
        if (METAL_BLOCKS.contains(n)) return METAL;
        if (ORGANIC_BLOCKS.contains(n)) return ORGANIC;
        if (n.endsWith("_leaves")) return ORGANIC;
        boolean woodName = false;
        for (String pre : WOOD_PREFIXES) {
            if (n.startsWith(pre)) { woodName = true; break; }
        }
        if (!woodName) return -1;
        for (String suffix : WOOD_SUFFIXES) {
            if (n.endsWith(suffix)) return WOOD;
        }
        return -1;
    }

    static String key(String world, int x, int y, int z) {
        return world + ':' + x + ':' + y + ':' + z;
    }

    /** Debt of a registered block; mutated only during the sweep (main thread). */
    private static final class Strain {
        final String world;
        final int x, y, z;
        final Material material;
        final int kind;
        double damage;

        Strain(String world, int x, int y, int z, Material material, int kind) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.material = material;
            this.kind = kind;
        }
    }
}
