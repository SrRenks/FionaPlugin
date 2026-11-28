import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

/**
 * Sprout: forest regrowth filter. Every sapling growth attempt goes through a
 * roll whose chance rises with the biome aptitude from BiomeCore. The module
 * works only on StructureGrowEvent, no per-tick sweep.
 */
public final class SproutModule implements EcoModule, Listener {
    private static final Set<Material> SAPLINGS = EnumSet.of(
            Material.OAK_SAPLING,
            Material.BIRCH_SAPLING,
            Material.SPRUCE_SAPLING,
            Material.JUNGLE_SAPLING,
            Material.ACACIA_SAPLING,
            Material.DARK_OAK_SAPLING,
            Material.CHERRY_SAPLING,
            Material.MANGROVE_PROPAGULE);

    private final JavaPlugin plugin;
    private final BiomeService core;
    private final Random rng = new Random();
    private double baseChance = 0.15;
    private boolean enabled;
    private boolean registered;
    private BukkitTask task;
    private long attempts;
    private long allowed;
    private long densityBlocked;
    private boolean density = true;
    private int minTreeDistance = 3;

    public SproutModule(JavaPlugin plugin, BiomeService core) {
        this.plugin = plugin;
        this.core = core;
    }

    @Override
    public String id() { return "sprout"; }

    @Override
    public void enable() {
        baseChance = plugin.getConfig().getDouble("sprout.base-chance", 0.15);
        density = plugin.getConfig().getBoolean("sprout.density", true);
        minTreeDistance = Math.max(1, plugin.getConfig().getInt("sprout.min-tree-distance", 3));
        enabled = plugin.getConfig().getBoolean("sprout.enabled", true);
        if (!enabled) return;
        if (!registered) {
            plugin.getServer().getPluginManager().registerEvents(this, plugin);
            registered = true;
        }
        plugin.getLogger().info("Sprout: enabled (base " + baseChance + ")");
        long statsSeconds = plugin.getConfig().getLong("sprout.stats-seconds", 0L);
        if (statsSeconds > 0 && task == null) {
            long period = statsSeconds * 20L;
            task = plugin.getServer().getScheduler().runTaskTimer(plugin,
                    () -> plugin.getLogger().info("Sprout: " + stats()), period, period);
        }
    }

    @Override
    public void disable() {
        enabled = false;
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (registered) {
            HandlerList.unregisterAll(this);
            registered = false;
        }
    }

    @EventHandler
    public void onTreeGrow(StructureGrowEvent event) {
        if (!enabled) return;
        Block bloco = event.getLocation().getBlock();
        Material tipo = bloco.getType();
        if (!SAPLINGS.contains(tipo)) return;
        double apt = core != null && core.loaded("sprout")
                ? core.aptitude("sprout", bloco.getWorld().getBiome(bloco.getLocation()),
                    "minecraft:" + tipo.getKey().getKey(), "temperate")
                : 1.0;
        double permit = baseChance * (0.4 + 0.6 * apt);
        attempts++;
        if (rng.nextDouble() > permit) {
            event.setCancelled(true);
            return;
        }
        if (density && tooClose(bloco, tipo)) {
            densityBlocked++;
            event.setCancelled(true);
            return;
        }
        allowed++;
    }

    /** Keeps a minimum spacing per species so a forest looks like the biome. */
    private boolean tooClose(Block sapling, Material type) {
        String prefix = type.name().replace("_SAPLING", "").replace("_PROPAGULE", "");
        for (int dx = -minTreeDistance; dx <= minTreeDistance; dx++) {
            for (int dy = -1; dy <= minTreeDistance; dy++) {
                for (int dz = -minTreeDistance; dz <= minTreeDistance; dz++) {
                    Material m = sapling.getRelative(dx, dy, dz).getType();
                    String name = m.name();
                    if (name.startsWith(prefix) && name.endsWith("_LOG")) return true;
                }
            }
        }
        return false;
    }

    public String stats() {
        return String.format("attempts=%d allowed=%d density=%d (%.0f%%)",
                attempts, allowed, densityBlocked, allowed * 100.0 / Math.max(1, attempts));
    }
}
