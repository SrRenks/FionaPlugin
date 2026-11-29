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

    private static final long DEFAULT_INTERVAL_SECONDS = 7200L;
    private static final double DEFAULT_DAMAGE_PER_HIT = 0.02;
    /** Guard rail against absurd config: above one day the tick period overflows. */
    private static final long MAX_INTERVAL_SECONDS = 86_400L;

    private final JavaPlugin plugin;
    /** String key "world:x:y:z" -> block debt, in placement order. */
    private final Map<String, Strain> registered = new LinkedHashMap<>();

    private final StructureTracker structures = new StructureTracker();
    private boolean houseDetection = true;
    private double houseProtection = 0.3;
    private BukkitTask task;
    private BukkitTask crackTask;
    private BukkitTask hotspotTask;
    private BukkitTask dirtyTask;
    private BukkitTask pistonTask;
    private BukkitTask saveTask;
    private final Map<String, Integer> crackStage = new java.util.HashMap<>();
    private boolean listening;
    private boolean enabled;
    private long intervalSeconds = DEFAULT_INTERVAL_SECONDS;
    private double damagePerHit = DEFAULT_DAMAGE_PER_HIT;
    private String decorativeMode = "normal";
    private double cosmeticChance = 0.005;
    private double decorativeProtection = 0.15;
    private double junkMultiplier = 2.0;
    private String redstoneMode = "protect";
    private DecayAudit audit;
    private boolean simulating;
    private long localOffset;
    private final DecayCounters counters = new DecayCounters();
    private int pistonBudget;
    private static final int PISTON_BUDGET = 200;
    private final java.util.Random rng = new java.util.Random();
    private final SweepEngine engine;
    private final StructureClassifier classifier;
    private final HotspotService hotspotService;
    private final CrackOverlay overlay;
    private final RepairService repairService;
    private final DecayPersistence persistence;
    private final ChunkDebtQueue chunkQueue;

    public DecayModule(JavaPlugin plugin, BiomeService core) {
        this.plugin = plugin;
        ModuleHooks hooks = new ModuleHooks();
        this.classifier = new StructureClassifier(
                new StructureClassifier.Wiring(plugin.getServer(), structures),
                () -> houseDetection, plugin.getLogger()::info);
        this.engine = new SweepEngine(
                new SweepEngine.Wiring(plugin.getServer(), registered, structures, core, counters, rng),
                sweepSettings(), hooks);
        this.hotspotService = new HotspotService(
                new HotspotService.Wiring(plugin.getServer(), structures, counters, rng), hooks);
        this.overlay = new CrackOverlay(new CrackOverlay.Wiring(
                plugin.getServer(), registered, structures, hotspotService, counters), () -> houseDetection);
        this.repairService = new RepairService(new RepairService.Wiring(
                registered, structures, counters), this::nowTicks, plugin.getLogger()::info);
        this.persistence = new DecayPersistence(new DecayPersistence.Wiring(
                plugin.getDataFolder(), plugin.getServer(), registered, structures, hotspotService), hooks);
        this.chunkQueue = new ChunkDebtQueue(plugin.getServer(), registered, engine);
    }

    /** Flat config snapshot for the sweep; rebuilt when {@code enable()} reads the file. */
    private SweepSettings sweepSettings() {
        return new SweepSettings(intervalSeconds, damagePerHit, cosmeticChance, houseDetection,
                houseProtection, junkMultiplier, decorativeProtection, decorativeMode, redstoneMode);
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

        houseDetection = cfg.getBoolean("decay.house-detection", true);
        houseProtection = cfg.getDouble("decay.house-protection", 0.3);
        decorativeMode = cfg.getString("decay.decorative", "normal");
        decorativeProtection = cfg.getDouble("decay.decorative-protection", 0.15);
        junkMultiplier = cfg.getDouble("decay.junk-multiplier", 2.0);
        cosmeticChance = cfg.getDouble("decay.cosmetic-chance", 0.005);
        chunkQueue.configure(cfg.getInt("decay.chunks-per-sweep", 4));
        redstoneMode = cfg.getString("decay.redstone", "protect");
        repairService.configure(cfg.getDouble("decay.repair-per-clay", 0.2),
                Math.max(1, cfg.getInt("decay.repair-levels-per-clay", 2)),
                Math.max(0.01, cfg.getDouble("decay.crack-level-damage", 0.1)));
        classifier.configure(cfg.getLong("decay.max-house-volume", 32768L));
        hotspotService.configure(Math.max(0L, cfg.getLong("decay.signal-ttl-seconds", 300L) * 20L),
                cfg.getBoolean("decay.particles", true), cfg.getBoolean("decay.entities", true));
        engine.configure(sweepSettings());
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        listening = true;
        long ticks = intervalSeconds * 20L;
        task = new BukkitRunnable() {
            @Override
            public void run() { sweep(); }
        }.runTaskTimer(plugin, ticks, ticks);
        crackTask = plugin.getServer().getScheduler().runTaskTimer(plugin, overlay::render, 20L, 20L);
        hotspotTask = plugin.getServer().getScheduler().runTaskTimer(plugin, hotspotService::advance, 80L, 80L);
        dirtyTask = plugin.getServer().getScheduler().runTaskTimer(plugin, classifier::flushDirty, 100L, 100L);
        pistonTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> pistonBudget = 0, 1L, 1L);
        persistence.load();
        saveTask = plugin.getServer().getScheduler().runTaskTimer(plugin, persistence::saveIfDue, 1200L, 1200L);
        enabled = true;
        plugin.getLogger().info("Decay: enabled (interval " + intervalSeconds + "s, damage/sweep "
                + damagePerHit + ", decorative=" + decorativeMode + ", house=" + houseDetection + ")");
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (crackTask != null) {
            crackTask.cancel();
            crackTask = null;
        }
        if (hotspotTask != null) {
            hotspotTask.cancel();
            hotspotTask = null;
        }
        if (dirtyTask != null) {
            dirtyTask.cancel();
            dirtyTask = null;
        }
        if (pistonTask != null) {
            pistonTask.cancel();
            pistonTask = null;
        }
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        if (listening) {
            HandlerList.unregisterAll(this);
            listening = false;
        }
        if (enabled) { persistence.save(); plugin.getLogger().info("Decay: disabled — " + stats()); }
        enabled = false;
        // Registry and accumulated damage are in memory on purpose: disable/enable
        // in the same JVM resumes where it stopped. A restart resets them.
    }

    /** Registers decayable blocks placed by players; the rest passes through. */
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!enabled) return;
        Block b = e.getBlockPlaced();
        structures.add(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        classifier.maybeClassify(b);
        int kind = DecayRegistry.kindOf(b.getType());
        if (kind < 0) {
            if (!b.getType().isSolid() || !DecayRegistry.decaysByDefault(b.getType())) return;
            kind = 3;
        }
        String world = b.getWorld().getName();
        Strain fresh = new Strain(world, b.getX(), b.getY(), b.getZ(), b.getType(), kind);
        fresh.lastTick = nowTicks();
        registered.put(DecayRegistry.key(world, b.getX(), b.getY(), b.getZ()), fresh);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(org.bukkit.event.block.BlockBreakEvent e) {
        if (!enabled) return;
        Block b = e.getBlock();
        if (hotspotService.removeByPlayer(e.getPlayer(), b)) return;
        structures.remove(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        StructureTracker.Cluster c = structures.at(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        if (c != null && c.house) classifier.classify(c, b.getWorld());
    }

    /**
     * Uma varredura = um hit. Itera sobre snapshot das chaves porque
     * breakNaturally() fires events that may touch the registry.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(org.bukkit.event.block.BlockPistonExtendEvent e) {
        if (hotspotService.movesSignal(e.getBlocks())) { e.setCancelled(true); return; }
        if (!pistonBudget(e.getBlocks().size())) { e.setCancelled(true); return; }
        moveAll(e.getBlocks(), e.getDirection());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(org.bukkit.event.block.BlockPistonRetractEvent e) {
        if (!e.isSticky()) return;
        if (hotspotService.movesSignal(e.getBlocks())) { e.setCancelled(true); return; }
        if (!pistonBudget(e.getBlocks().size())) { e.setCancelled(true); return; }
        moveAll(e.getBlocks(), e.getDirection().getOppositeFace());
    }

    /** A piston clock cannot move thousands of blocks per tick without being cancelled. */
    private boolean pistonBudget(int moves) {
        if (pistonBudget + moves > PISTON_BUDGET) return false;
        pistonBudget += moves;
        return true;
    }

    /** Carries the damage debt when a piston moves a tracked block. */
    private void moveAll(java.util.List<Block> blocks, org.bukkit.block.BlockFace dir) {
        for (Block b : blocks) {
            String oldKey = DecayRegistry.key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
            Strain s = registered.remove(oldKey);
            structures.remove(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
            hotspotService.lostSignal(b.getX(), b.getY(), b.getZ());
            Block to = b.getRelative(dir);
            if (s == null) continue;
            Strain moved = new Strain(to.getWorld().getName(), to.getX(), to.getY(), to.getZ(), s.material, s.kind);
            moved.damage = s.damage;
            moved.lastTick = nowTicks();
            registered.put(DecayRegistry.key(to.getWorld().getName(), to.getX(), to.getY(), to.getZ()), moved);
            StructureTracker.Cluster c = structures.add(to.getWorld().getName(), to.getX(), to.getY(), to.getZ());
            classifier.markDirty(to.getWorld().getName(), c.id);
        }
    }

    /** Command helper: prints the cluster data for a position in one world. */
    public String classifyAt(World world, int x, int y, int z) {
        StructureTracker.Cluster c = structures.at(world.getName(), x, y, z);
        if (c == null) return "no structure at " + x + "," + y + "," + z;
        classifier.classify(c, world);
        return "volume=" + c.volume() + " bbox=" + c.minX + "," + c.minY + "," + c.minZ
                + ".." + c.maxX + "," + c.maxY + "," + c.maxZ + " house=" + c.house;
    }

    private void sweep() {
        if (registered.isEmpty()) return;
        long now = nowTicks();
        engine.sweep(now);
        chunkQueue.process(now);
    }

    /** Policy for a registered block: redstone exempt, houses structural, decoration cosmetic. */
    public DecayPolicy.Kind policyKind(Block b) {
        return engine.policyKind(b);
    }

    /** Ruin when the cluster lost at least 40% of the volume it had when first classified. */
    private void refreshRuins() {
        for (StructureTracker.Cluster c : new java.util.ArrayList<>(structures.clusters().values())) {
            if (c.ruin) continue;
            if (c.originalVolume <= 0) { c.originalVolume = c.volume(); continue; }
            if (c.volume() <= c.originalVolume * 0.6) {
                c.ruin = true;
                plugin.getLogger().info("Decay ruin cluster=" + c.id + " volume=" + c.volume()
                        + "/" + c.originalVolume);
            }
        }
    }

    /** Clay is the only repair material: right-click a damaged block with clay in hand. */
    @EventHandler(ignoreCancelled = true)
    public void onRepair(org.bukkit.event.player.PlayerInteractEvent e) {
        if (!enabled) return;
        repairService.onRepair(e);
    }

    /** Test helper: current damage of a registered block in the given world, or -1. */
    public double damageAt(World world, int x, int y, int z) {
        Strain s = registered.get(DecayRegistry.key(world.getName(), x, y, z));
        return s == null ? -1 : s.damage;
    }

    /** Registers every non-air block in the box as if a player had built it. */
    public String importArea(World world, int x1, int y1, int z1, int x2, int y2, int z2) {
        int n = 0;
        int minX = Math.min(x1, x2), maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2), maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2), maxZ = Math.max(z1, z2);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (b.getType().isAir()) continue;
                    int kind = DecayRegistry.kindOf(b.getType());
                    if (kind < 0) {
                        if (!b.getType().isSolid()) continue;
                        kind = 3;
                    }
                    Strain imported = new Strain(world.getName(), x, y, z, b.getType(), kind);
                    imported.lastTick = nowTicks();
                    registered.put(DecayRegistry.key(world.getName(), x, y, z), imported);
                    structures.add(world.getName(), x, y, z);
                    n++;
                }
            }
        }
        for (StructureTracker.Cluster c : new java.util.ArrayList<>(structures.clusters().values())) classifier.classify(c, world);
        return "imported=" + n + " clusters=" + structures.clusterCount();
    }

    /**
     * Fast-forward: runs sweeps as if the given number of in-game days passed.
     * The offset advances before each sweep and is kept afterwards, so repeated
     * calls add up and a restart resumes at the simulated time.
     */
    public String simulate(int days, int dayMinutes) {
        long sweeps = (long) days * dayMinutes * 60L / Math.max(1, intervalSeconds);
        sweeps = Math.min(sweeps, 10000);
        long step = Math.max(20L, intervalSeconds * 20L);
        simulating = true;
        try {
            for (long i = 0; i < sweeps; i++) {
                localOffset += step;
                sweep();
                hotspotService.advance();
            }
        } finally {
            simulating = false;
        }
        persistence.save();
        return "simulated days=" + days + " sweeps=" + sweeps + " " + stats();
    }

    /** Damage owed for the elapsed server ticks at the configured interval. */
    static double damageFor(long elapsedTicks, long intervalSeconds, double hit, double rate) {
        if (elapsedTicks <= 0 || intervalSeconds <= 0) return 0;
        return hit * rate * (elapsedTicks / (20.0 * intervalSeconds));
    }

    private long nowTicks() {
        return FionaServices.clock().ticks() + localOffset;
    }

    public void setAudit(DecayAudit audit) {
        this.audit = audit;
    }

    /** Reconciles the registry with the world after a rollback. */
    public String resync(World world, int centerX, int centerZ, int radius) {
        int restored = 0, pruned = 0;
        int r2 = radius * radius;
        for (String key : new ArrayList<>(registered.keySet())) {
            Strain s = registered.get(key);
            if (s == null || !s.world.equals(world.getName())) continue;
            int dx = s.x - centerX, dz = s.z - centerZ;
            if (dx * dx + dz * dz > r2) continue;
            if (!world.isChunkLoaded(s.x >> 4, s.z >> 4)) continue;
            Block b = world.getBlockAt(s.x, s.y, s.z);
            if (b.getType() == s.material) continue;
            if (b.getType().isAir()) {
                registered.remove(key);
                structures.remove(s.world, s.x, s.y, s.z);
                pruned++;
            } else {
                int kind = DecayRegistry.kindOf(b.getType());
                if (kind < 0) kind = 3;
                Strain fresh = new Strain(s.world, s.x, s.y, s.z, b.getType(), kind);
                fresh.lastTick = nowTicks();
                registered.put(key, fresh);
                restored++;
            }
        }
        persistence.save();
        return "resync restored=" + restored + " pruned=" + pruned + " " + stats()
                + (audit == null ? "" : " " + audit.stats());
    }

    /** Connects the engine, hotspot and persistence callbacks back to the module state. */
    private final class ModuleHooks implements SweepEngine.Hooks, HotspotService.Hooks, DecayPersistence.Hooks {
        @Override
        public void openHotspot(Strain s, Block b) {
            hotspotService.open(s, b);
        }

        @Override
        public void afterBreak(Strain s, Block b) {
            hotspotService.afterBreak(s, b);
        }

        @Override
        public DecayPolicy.Kind policy(Block b) {
            return DecayModule.this.policyKind(b);
        }

        @Override
        public long nowTicks() {
            return DecayModule.this.nowTicks();
        }

        @Override
        public boolean simulating() {
            return simulating;
        }

        @Override
        public void refreshRuins() {
            DecayModule.this.refreshRuins();
        }

        @Override
        public long simulatedOffset() {
            return localOffset;
        }

        @Override
        public void simulatedOffset(long ticks) {
            localOffset = Math.max(0L, ticks);
        }

        @Override
        public void classify(StructureTracker.Cluster cluster, String worldName) {
            World w = plugin.getServer().getWorld(worldName);
            if (w != null) classifier.classify(cluster, w);
        }

        @Override
        public void auditRemoval(org.bukkit.block.BlockState state) {
            if (audit != null) audit.removal(state);
        }

        @Override
        public void info(String message) {
            plugin.getLogger().info(message);
        }

        @Override
        public void warn(String message) {
            plugin.getLogger().warning(message);
        }

        @Override
        public String stats() {
            return DecayModule.this.stats();
        }
    }

    public String stats() {
        return counters.stats(registered.size());
    }


    /** True for solids that decay under the stone profile when no specific kind applies. */

}
