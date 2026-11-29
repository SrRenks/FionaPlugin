import org.bukkit.*;
import org.bukkit.block.Barrel;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import io.papermc.paper.registry.tag.TagKey;
import org.bukkit.command.Command;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import net.kyori.adventure.text.Component;

import java.io.File;
import java.util.*;

/**
 * Fauna module: K per region, trough = barrel with a real inventory (hopper/comparator),
 * exposed reachable water (raycast), vigor per in-game day with variance,
 * catch-up on chunk load and persistence in state.yml.
 */
public final class FaunaModule implements Listener, EcoModule {
    private final FaunaHerd herd = new FaunaHerd();
    private final Map<UUID, FaunaAnimal> animals = herd.animals;
    private final Set<String> pens = herd.pens;
    private final Set<Long> seeded = herd.seeded;
    private final Map<String, Long> penLastBreed = herd.penLastBreed;
    private final Queue<LivingEntity> catchupQueue = herd.catchupQueue;
    private FaunaPersistence persistence;
    private FaunaVitality vitality;
    private FaunaBreeding breeding;
    private FaunaSpawning spawning;
    private FaunaProducts products;
    private FaunaRide ride;
    private FaunaPen penService;
    private FaunaCommands commands;
    private final Random rng = new Random();
    private long lastWantDay = -1;
    private boolean ticking = true;
    private FaunaSettings settings;
    private FaunaClock clock;
    private final FaunaCounters counters = new FaunaCounters();
    private final JavaPlugin plugin;
    private final BiomeService biomeCore;
    private World world;

    public FaunaModule(JavaPlugin plugin, BiomeService core) {
        this.plugin = plugin;
        this.biomeCore = core;
    }

    @Override
    public String id() { return "fauna"; }

    @Override
    public void enable() {
        settings = FaunaSettings.from(plugin.getConfig());
        clock = new FaunaClock(settings.daySeconds);
        persistence = new FaunaPersistence(plugin, herd, clock::nowDay, clock::baseDay);
        world = plugin.getServer().getWorlds().get(0);
        vitality = new FaunaVitality(new FaunaVitality.Wiring(
                biomeCore, settings, herd, clock, counters, rng, world, this::log, persistence::save));
        breeding = new FaunaBreeding(new FaunaBreeding.Wiring(
                biomeCore, settings, herd, vitality, clock, rng, this::log));
        spawning = new FaunaSpawning(new FaunaSpawning.Wiring(
                biomeCore, settings, herd, vitality, rng, world, this::log));
        products = new FaunaProducts(new FaunaProducts.Wiring(herd, vitality, rng, this::log));
        ride = new FaunaRide(new FaunaRide.Wiring(herd, vitality, this::log));
        penService = new FaunaPen(new FaunaPen.Wiring(plugin, herd, clock, counters, this::log));
        commands = new FaunaCommands(new FaunaCommands.Wiring(plugin, biomeCore, settings, herd, clock,
                counters, vitality, breeding, spawning, persistence, world,
                () -> { ticking = !ticking; return ticking; }, this::tick, this::log));
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getPluginManager().registerEvents(breeding, plugin);
        plugin.getServer().getPluginManager().registerEvents(spawning, plugin);
        plugin.getServer().getPluginManager().registerEvents(products, plugin);
        plugin.getServer().getPluginManager().registerEvents(ride, plugin);
        plugin.getServer().getPluginManager().registerEvents(penService, plugin);
        persistence.load();
        new BukkitRunnable() { @Override public void run() { tick(); } }.runTaskTimer(plugin, 20L, 20L);
        new BukkitRunnable() { @Override public void run() { persistence.save(); } }.runTaskTimer(plugin, 600L, 600L);
        new BukkitRunnable() { @Override public void run() { vitality.drainCatchup(); } }.runTaskTimer(plugin, 1L, 1L);
        plugin.getLogger().info("Fauna v4: K=" + settings.k + " day=" + settings.dayMillis + "ms catchup=" + settings.maxCatchDays + "d");
    }

    @Override
    public void disable() {
        persistence.save();
    }

    private long nowDay() { return clock.nowDay(); }

    // ---------- day / vigor ----------
    @Override
    public void tick() {
        if (!ticking) return;
        long day = clock.nowDay();
        boolean advanced = vitality.tickEntities(day);
        if (day != lastWantDay) { lastWantDay = day; spawning.manageSpawn(); }
        if (advanced) { breeding.penBreedingSince(); persistence.save(); }
        // guarda: composteiro nunca fica em 8 (bone meal); 8 vira 7
        for (String pk : pens) {
            Location penLoc = FaunaPositions.str2loc(pk);
            if (penLoc == null || penLoc.getBlock().getType() != Material.COMPOSTER) continue;
            if (penLoc.getBlock().getBlockData() instanceof Levelled lev && lev.getLevel() >= 8) {
                lev.setLevel(7);
                penLoc.getBlock().setBlockData(lev, false);
                log("{\"ev\":\"bonemeal_blocked\"}");
            }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        vitality.onChunkLoad(e);
    }

    // ---------- comandos ----------
    public boolean handleCommand(CommandSender s, String[] a) {
        return commands.handleCommand(s, a);
    }

    private void log(String json) {
        try (java.io.FileWriter fw = new java.io.FileWriter(new File(plugin.getDataFolder(), "events.log"), true)) {
            fw.write(json + "\n");
        } catch (Exception ignored) {}
    }
}
