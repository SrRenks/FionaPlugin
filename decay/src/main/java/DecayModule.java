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

    private static final long DEFAULT_INTERVAL_SECONDS = 7200L;
    private static final double DEFAULT_DAMAGE_PER_HIT = 0.02;
    /** Guard rail against absurd config: above one day the tick period overflows. */
    private static final long MAX_INTERVAL_SECONDS = 86_400L;

    private final JavaPlugin plugin;
    private final BiomeService core;
    /** String key "world:x:y:z" -> block debt, in placement order. */
    private final Map<String, Strain> registered = new LinkedHashMap<>();

    private final StructureTracker structures = new StructureTracker();
    private boolean houseDetection = true;
    private double houseProtection = 0.3;
    private BukkitTask task;
    private BukkitTask crackTask;
    private BukkitTask hotspotTask;
    private final java.util.Map<Integer, Hotspot> hotspots = new java.util.HashMap<>();
    private final java.util.Set<Long> seenSignals = new java.util.HashSet<>();
    private final Map<Long, Long> signalSince = new java.util.HashMap<>();
    private long signalTtlTicks = 6000L;
    private final Map<Integer, Integer> hotspotGen = new java.util.HashMap<>();
    private final java.util.Set<String> dirtyClusters = new java.util.HashSet<>();
    private final Map<String, Integer> crackStage = new java.util.HashMap<>();
    private boolean listening;
    private boolean enabled;
    private long intervalSeconds = DEFAULT_INTERVAL_SECONDS;
    private double damagePerHit = DEFAULT_DAMAGE_PER_HIT;
    private long broken;
    private long cracksSent;
    private long lastSave;
    private String decorativeMode = "normal";
    private double cosmeticChance = 0.005;
    private double decorativeProtection = 0.15;
    private double junkMultiplier = 2.0;
    private long cosmeticWear;
    private double repairPerClay = 0.2;
    private int chunkBudget = 4;
    private String redstoneMode = "protect";
    private boolean entitiesEnabled = true;
    private double crackLevelDamage = 0.1;
    private int repairLevelsPerClay = 2;
    private final Map<Integer, Long> repairCooldown = new java.util.HashMap<>();
    private long maxHouseVolume = 32768L;
    private long repaired;
    private long particles;
    private DecayAudit audit;
    private boolean particlesEnabled = true;
    private boolean simulating;
    private long localOffset;
    private int pistonBudget;
    private static final int PISTON_BUDGET = 200;
    private final java.util.Random rng = new java.util.Random();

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

        houseDetection = cfg.getBoolean("decay.house-detection", true);
        houseProtection = cfg.getDouble("decay.house-protection", 0.3);
        decorativeMode = cfg.getString("decay.decorative", "normal");
        decorativeProtection = cfg.getDouble("decay.decorative-protection", 0.15);
        junkMultiplier = cfg.getDouble("decay.junk-multiplier", 2.0);
        particlesEnabled = cfg.getBoolean("decay.particles", true);
        signalTtlTicks = Math.max(0L, cfg.getLong("decay.signal-ttl-seconds", 300L) * 20L);
        cosmeticChance = cfg.getDouble("decay.cosmetic-chance", 0.005);
        repairPerClay = cfg.getDouble("decay.repair-per-clay", 0.2);
        chunkBudget = Math.max(0, cfg.getInt("decay.chunks-per-sweep", 4));
        redstoneMode = cfg.getString("decay.redstone", "protect");
        entitiesEnabled = cfg.getBoolean("decay.entities", true);
        crackLevelDamage = Math.max(0.01, cfg.getDouble("decay.crack-level-damage", 0.1));
        repairLevelsPerClay = Math.max(1, cfg.getInt("decay.repair-levels-per-clay", 2));
        maxHouseVolume = cfg.getLong("decay.max-house-volume", 32768L);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        listening = true;
        long ticks = intervalSeconds * 20L;
        task = new BukkitRunnable() {
            @Override
            public void run() { sweep(); }
        }.runTaskTimer(plugin, ticks, ticks);
        crackTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::renderCracks, 20L, 20L);
        hotspotTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::advanceHotspots, 80L, 80L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::flushDirty, 100L, 100L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> pistonBudget = 0, 1L, 1L);
        loadState();
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (System.currentTimeMillis() - lastSave > 60_000) saveState();
        }, 1200L, 1200L);
        enabled = true;
        plugin.getLogger().info("Decay: enabled (interval " + intervalSeconds + "s, damage/sweep "
                + damagePerHit + ", decorative=" + decorativeMode + ", house=" + houseDetection + ")");
    }

    private void saveState() {
        try {
            org.bukkit.configuration.file.YamlConfiguration y = new org.bukkit.configuration.file.YamlConfiguration();
            for (Strain s : registered.values()) {
                String path = "blocks." + s.world + ":" + s.x + ":" + s.y + ":" + s.z;
                y.set(path + ".material", s.material.name());
                y.set(path + ".kind", s.kind);
                y.set(path + ".damage", s.damage);
                y.set(path + ".lastTick", s.lastTick);
            }
            saveHotspots(y);
            java.io.File f = new java.io.File(plugin.getDataFolder(), "decay-state.yml");
            f.getParentFile().mkdirs();
            y.save(f);
            lastSave = System.currentTimeMillis();
        } catch (Exception ex) {
            plugin.getLogger().warning("Decay: save failed " + ex.getMessage());
        }
    }

    private void loadState() {
        java.io.File f = new java.io.File(plugin.getDataFolder(), "decay-state.yml");
        if (!f.isFile()) return;
        try {
            org.bukkit.configuration.file.YamlConfiguration y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f);
            org.bukkit.configuration.ConfigurationSection root = y.getConfigurationSection("blocks");
            if (root == null) { loadHotspots(y); return; }
            for (String k : root.getKeys(false)) {
                String[] p = k.split(":");
                if (p.length != 4) continue;
                int x = Integer.parseInt(p[1]), yy = Integer.parseInt(p[2]), z = Integer.parseInt(p[3]);
                Material m = Material.matchMaterial(root.getString(k + ".material", "OAK_PLANKS"));
                if (m == null) continue;
                Strain s = new Strain(p[0], x, yy, z, m, root.getInt(k + ".kind", 0));
                s.damage = root.getDouble(k + ".damage", 0);
                s.lastTick = root.getLong(k + ".lastTick", 0L);
                if (s.lastTick <= 0) s.lastTick = nowTicks();
                registered.put(k, s);
                structures.add(x, yy, z);
            }
            for (StructureTracker.Cluster c : structures.clusters().values()) classify(c, plugin.getServer().getWorlds().get(0));
            loadHotspots(y);
            plugin.getLogger().info("Decay: restored " + registered.size() + " blocks, "
                    + structures.clusterCount() + " structures");
        } catch (Exception ex) {
            plugin.getLogger().warning("Decay: load failed " + ex.getMessage());
        }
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
        if (listening) {
            HandlerList.unregisterAll(this);
            listening = false;
        }
        if (enabled) { saveState(); plugin.getLogger().info("Decay: disabled — " + stats()); }
        enabled = false;
        // Registry and accumulated damage are in memory on purpose: disable/enable
        // in the same JVM resumes where it stopped. A restart resets them.
    }

    /** Registers decayable blocks placed by players; the rest passes through. */
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!enabled) return;
        Block b = e.getBlockPlaced();
        structures.add(b.getX(), b.getY(), b.getZ());
        maybeClassify(b);
        int kind = kindOf(b.getType());
        if (kind < 0) {
            if (!b.getType().isSolid() || !decaysByDefault(b.getType())) return;
            kind = 3;
        }
        String world = b.getWorld().getName();
        Strain fresh = new Strain(world, b.getX(), b.getY(), b.getZ(), b.getType(), kind);
        fresh.lastTick = nowTicks();
        registered.put(key(world, b.getX(), b.getY(), b.getZ()), fresh);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(org.bukkit.event.block.BlockBreakEvent e) {
        if (!enabled) return;
        Block b = e.getBlock();
        for (Hotspot h : hotspots.values()) {
            if (h.removeByPlayer(b.getX(), b.getY(), b.getZ())) {
                signalSince.remove(Hotspot.key(b.getX(), b.getY(), b.getZ()));
                if (e.getPlayer() != null)
                    e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text(
                            "Sinal removido " + h.standing() + "/" + h.needed));
                b.getWorld().spawnParticle(org.bukkit.Particle.SMOKE, b.getLocation().add(0.5, 0.5, 0.5),
                        6, 0.3, 0.3, 0.3, 0);
                b.getWorld().playSound(b.getLocation(), org.bukkit.Sound.BLOCK_CAVE_VINES_BREAK, 0.7f, 1.0f);
                plugin.getLogger().info("Decay signal removed " + h.stats());
                if (h.closed()) plugin.getLogger().info("Decay hotspot resolved " + h.stats());
                return;
            }
        }
        structures.remove(b.getX(), b.getY(), b.getZ());
        StructureTracker.Cluster c = structures.at(b.getX(), b.getY(), b.getZ());
        if (c != null && c.house) classify(c, b.getWorld());
    }

    /**
     * Uma varredura = um hit. Itera sobre snapshot das chaves porque
     * breakNaturally() fires events that may touch the registry.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(org.bukkit.event.block.BlockPistonExtendEvent e) {
        if (movesSignal(e.getBlocks())) { e.setCancelled(true); return; }
        if (!pistonBudget(e.getBlocks().size())) { e.setCancelled(true); return; }
        moveAll(e.getBlocks(), e.getDirection());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(org.bukkit.event.block.BlockPistonRetractEvent e) {
        if (!e.isSticky()) return;
        if (movesSignal(e.getBlocks())) { e.setCancelled(true); return; }
        if (!pistonBudget(e.getBlocks().size())) { e.setCancelled(true); return; }
        moveAll(e.getBlocks(), e.getDirection().getOppositeFace());
    }

    /** A piston clock cannot move thousands of blocks per tick without being cancelled. */
    private boolean pistonBudget(int moves) {
        if (pistonBudget + moves > PISTON_BUDGET) return false;
        pistonBudget += moves;
        return true;
    }

    /** Special vines and cobwebs cannot be pushed: a piston clock would launder the counter. */
    private boolean movesSignal(java.util.List<Block> blocks) {
        for (Block b : blocks) {
            for (Hotspot h : hotspots.values()) {
                if (h.signals().containsKey(Hotspot.key(b.getX(), b.getY(), b.getZ()))) return true;
            }
        }
        return false;
    }

    /** Carries the damage debt when a piston moves a tracked block. */
    private void moveAll(java.util.List<Block> blocks, org.bukkit.block.BlockFace dir) {
        for (Block b : blocks) {
            String oldKey = key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
            Strain s = registered.remove(oldKey);
            structures.remove(b.getX(), b.getY(), b.getZ());
            dropSignal(b.getX(), b.getY(), b.getZ());
            Block to = b.getRelative(dir);
            if (s == null) continue;
            Strain moved = new Strain(to.getWorld().getName(), to.getX(), to.getY(), to.getZ(), s.material, s.kind);
            moved.damage = s.damage;
            moved.lastTick = nowTicks();
            registered.put(key(to.getWorld().getName(), to.getX(), to.getY(), to.getZ()), moved);
            StructureTracker.Cluster c = structures.add(to.getX(), to.getY(), to.getZ());
            dirtyClusters.add(to.getWorld().getName() + ":" + c.id);
        }
    }

    private void dropSignal(int x, int y, int z) {
        for (Hotspot h : hotspots.values()) h.lostWithoutPlayer(x, y, z);
    }

    /** Reclassifies at most four piston-touched clusters per pass. */
    private void flushDirty() {
        int done = 0;
        for (String id : new java.util.ArrayList<>(dirtyClusters)) {
            if (done++ >= 4) break;
            dirtyClusters.remove(id);
            String[] p = id.split(":");
            World w = plugin.getServer().getWorld(p[0]);
            StructureTracker.Cluster c = null;
            for (StructureTracker.Cluster cand : structures.clusters().values()) {
                if (String.valueOf(cand.id).equals(p[1])) { c = cand; break; }
            }
            if (w != null && c != null && houseDetection) classify(c, w);
        }
    }

    /** Reclassifies the cluster after a placement, bounded by volume. */
    private void maybeClassify(Block b) {
        if (!houseDetection) return;
        StructureTracker.Cluster c = structures.at(b.getX(), b.getY(), b.getZ());
        if (c == null || c.volume() < 8 || c.volume() % 4 != 0) return;
        classify(c, b.getWorld());
    }

    private void classify(StructureTracker.Cluster c, World world) {
        if (c.originalVolume <= 0) c.originalVolume = c.volume();
        long bboxVolume = (long) (c.maxX - c.minX + 1) * (c.maxY - c.minY + 1) * (c.maxZ - c.minZ + 1);
        HouseClassifier.Grid grid = (x, y, z) -> structural(world.getBlockAt(x, y, z));
        HouseClassifier.Metrics metrics = HouseClassifier.measure(grid, c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ);
        int utility = 0, redstone = 0, decorative = 0, logic = 0;
        for (Long bk : c.blocks.keySet()) {
            int[] bp = HouseClassifier.unkey(bk);
            org.bukkit.Material m = world.getBlockAt(bp[0], bp[1], bp[2]).getType();
            String name = m.name();
            if (isUtility(name)) utility++;
            if (isDecorative(name)) decorative++;
            if (DecayPolicy.isRedstone(name)) redstone++;
            if (DecayPolicy.isRedstoneLogic(name) && m.isSolid()) logic++;
        }
        c.redstoneRatio = c.volume() == 0 ? 0 : (double) redstone / c.volume();
        c.logicShare = c.volume() == 0 ? 0 : (double) logic / c.volume();
        StructureProfile.Vars vars = new StructureProfile.Vars(c.volume(), (int) Math.min(Integer.MAX_VALUE, bboxVolume),
                metrics.interior(), metrics.roof(), utility, redstone, decorative);
        c.profile = bboxVolume > maxHouseVolume ? StructureProfile.Kind.DECORATION : StructureProfile.classify(vars);
        c.house = c.profile == StructureProfile.Kind.HOUSE;
        if (c.house) c.wasHouse = true;
        plugin.getLogger().info("Decay classify " + HouseClassifier.explain(grid, c.minX, c.minY,
                c.minZ, c.maxX, c.maxY, c.maxZ) + " house=" + c.house
                + " sample=" + world.getBlockAt(c.minX, c.minY, c.minZ).getType()
                + "/" + world.getBlockAt((c.minX + c.maxX) / 2, c.minY, (c.minZ + c.maxZ) / 2).getType()
                + "/" + world.getBlockAt((c.minX + c.maxX) / 2, c.maxY + 1, (c.minZ + c.maxZ) / 2).getType()
                + "/" + world.getBlockAt((c.minX + c.maxX) / 2, c.minY - 1, (c.minZ + c.maxZ) / 2).getType());
    }

    /** Decoration blocks do not count as walls, floors or roofs. */
    private static boolean structural(Block b) {
        org.bukkit.Material m = b.getType();
        if (!m.isSolid()) return false;
        String n = m.name();
        if (n.endsWith("_FENCE") || n.endsWith("_FENCE_GATE") || n.endsWith("_SIGN")
                || n.endsWith("_WALL_SIGN") || n.endsWith("_HANGING_SIGN") || n.endsWith("_BANNER")
                || n.endsWith("_CARPET") || n.endsWith("_BUTTON") || n.endsWith("_PRESSURE_PLATE")
                || n.endsWith("_TRAPDOOR") || n.contains("FLOWER_POT") || n.endsWith("_TORCH")
                || n.endsWith("LANTERN") || n.endsWith("_CHAIN") || n.equals("CHAIN")) return false;
        return true;
    }

    /** true quando o bloco pertence a uma estrutura classificada como casa. */
    public boolean houseAt(int x, int y, int z) {
        StructureTracker.Cluster c = structures.at(x, y, z);
        return c != null && (c.house || c.wasHouse);
    }

    /** Command helper: prints the cluster data for a position. */
    public String classifyAt(int x, int y, int z) {
        StructureTracker.Cluster c = structures.at(x, y, z);
        if (c == null) return "no structure at " + x + "," + y + "," + z;
        classify(c, plugin.getServer().getWorlds().get(0));
        return "volume=" + c.volume() + " bbox=" + c.minX + "," + c.minY + "," + c.minZ
                + ".." + c.maxX + "," + c.maxY + "," + c.maxZ + " house=" + c.house;
    }

    private void sweep() {
        if (registered.isEmpty()) return;
        long now = nowTicks();
        for (String key : new ArrayList<>(registered.keySet())) {
            Strain s = registered.get(key);
            if (s == null) continue;
            Block b = liveBlock(key, s);
            if (b == null) continue;
            applyStrain(key, s, b, now);
        }
        processChunkQueue(now);
    }

    private void applyStrain(String key, Strain s, Block b, long now) {
        DecayPolicy.Kind policy = policyKind(b);
        if (policy == DecayPolicy.Kind.NONE) { registered.remove(key); return; }
        if (policy == DecayPolicy.Kind.COSMETIC) {
            if (rng.nextDouble() < cosmeticChance) cosmeticWear(b);
            return;
        }
        long elapsed = now - s.lastTick;
        if (elapsed <= 0) return;
        s.lastTick = now;
        float rate = rateAt(b, s.kind);
        double before = s.damage;
        s.damage += damageFor(elapsed, intervalSeconds, damagePerHit, rate);
        if (before < 0.25 && s.damage >= 0.25) openHotspot(s, b);
        if (s.damage >= 1.0) breakNow(key, s, b, rate);
    }

    /** Loads a few chunks with tracked blocks, settles their debt and unloads them. */
    private void processChunkQueue(long now) {
        if (chunkBudget <= 0) return;
        Map<String, java.util.List<String>> byChunk = new java.util.HashMap<>();
        for (Map.Entry<String, Strain> e : registered.entrySet()) {
            Strain s = e.getValue();
            String ck = s.world + ':' + (s.x >> 4) + ':' + (s.z >> 4);
            byChunk.computeIfAbsent(ck, x -> new java.util.ArrayList<>()).add(e.getKey());
        }
        int budget = chunkBudget;
        for (Map.Entry<String, java.util.List<String>> e : byChunk.entrySet()) {
            if (budget <= 0) break;
            String[] parts = e.getKey().split(":");
            World w = plugin.getServer().getWorld(parts[0]);
            if (w == null) continue;
            int cx = Integer.parseInt(parts[1]), cz = Integer.parseInt(parts[2]);
            if (w.isChunkLoaded(cx, cz) || playersIn(w, cx, cz)) continue;
            w.getChunkAt(cx, cz);
            for (String k : e.getValue()) {
                Strain s = registered.get(k);
                if (s == null) continue;
                Block b = w.getBlockAt(s.x, s.y, s.z);
                if (b.getType() != s.material) { registered.remove(k); continue; }
                applyStrain(k, s, b, now);
            }
            w.unloadChunk(cx, cz, false);
            budget--;
        }
    }

    private static boolean playersIn(World w, int cx, int cz) {
        for (org.bukkit.entity.Player p : w.getPlayers()) {
            if ((p.getLocation().getBlockX() >> 4) == cx && (p.getLocation().getBlockZ() >> 4) == cz) return true;
        }
        return false;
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
    /** Policy for a registered block: redstone exempt, houses structural, decoration cosmetic. */
    public DecayPolicy.Kind policyKind(Block b) {
        StructureTracker.Cluster c = structures.at(b.getX(), b.getY(), b.getZ());
        boolean redstone = touchesRedstone(b);
        String name = b.getType().name();
        if (redstone && DecayPolicy.isRedstoneMasonry(name)) redstone = false;       // block/lamp age
        if (redstone && !"protect".equalsIgnoreCase(redstoneMode)
                && c != null && c.logicShare > 0.8) redstone = false;                  // shell ages outside protect
        if (redstone && "decay".equalsIgnoreCase(redstoneMode)) redstone = false;
        if (redstone && "ruin-only".equalsIgnoreCase(redstoneMode) && c != null && c.ruin) redstone = false;
        return DecayPolicy.classify(c != null && (c.house || c.wasHouse), redstone, decorativeMode);
    }

    private static boolean touchesRedstone(Block b) {
        return DecayPolicy.isRedstone(b.getType().name());
    }

    /** Cosmetic wear: vines and cobwebs, never destruction. */
    private void cosmeticWear(Block b) {
        StructureTracker.Cluster c = structures.at(b.getX(), b.getY(), b.getZ());
        int placed = c == null ? 0 : Disrepair.place(b.getWorld(), c, 1, 1);
        if (placed == 0) placed = Disrepair.cosmetic(b.getWorld(), b, rng);
        if (placed > 0) cosmeticWear++;
    }

    /** Damage crossing 25% opens a hotspot: special signals warn of the coming crack. */
    private void openHotspot(Strain s, Block b) {
        if (policyKind(b) == DecayPolicy.Kind.NONE || policyKind(b) == DecayPolicy.Kind.COSMETIC) return;
        StructureTracker.Cluster c = structures.at(s.x, s.y, s.z);
        if (c == null) return;
        Hotspot h = hotspots.get(c.id);
        if (h == null) {
            int needed = Math.max(4, Math.min(20, c.volume() / 24));
            int gen = hotspotGen.merge(c.id, 1, Integer::sum);
            h = new Hotspot(b.getWorld().getName(), c, c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ, needed, gen);
            hotspots.put(c.id, h);
            plugin.getLogger().info("Decay hotspot at " + c.minX + "," + c.minY + "," + c.minZ + " needed=" + needed);
        }
    }

    /** Spawns one warning signal per pass; signals inside and outside alternate. */
    private void advanceHotspots() {
        refreshRuins();
        for (Hotspot h : new java.util.ArrayList<>(hotspots.values())) {
            World world = plugin.getServer().getWorld(h.world);
            if (world == null) continue;
            if (h.cracked() || h.closed()) continue;
            for (Long k : new java.util.ArrayList<>(h.signals().keySet())) {
                int[] p = HouseClassifier.unkey(k);
                Block b = world.getBlockAt(p[0], p[1], p[2]);
                if (b.getType() != Material.VINE && b.getType() != Material.COBWEB) {
                    h.lostWithoutPlayer(p[0], p[1], p[2]);
                    signalSince.remove(k);
                    plugin.getLogger().info("Decay signal lost without a player at " + p[0] + "," + p[1] + "," + p[2]);
                } else if (signalTtlTicks > 0) {
                    long since = signalSince.computeIfAbsent(k, x -> nowTicks());
                    if (nowTicks() - since > signalTtlTicks) {
                        b.setType(Material.AIR, false);
                        h.lostWithoutPlayer(p[0], p[1], p[2]);
                        signalSince.remove(k);
                        plugin.getLogger().info("Decay signal expired at " + p[0] + "," + p[1] + "," + p[2]);
                    }
                }
            }
            if (!h.cracked() && h.standing() == 0 && h.dormantUntil() > 0) {
                if (simulating || nowTicks() >= h.dormantUntil()) h.clearDormancy();
                else continue;
            }
            decayEntities(world, h);
            if (particlesEnabled) {
                StructureTracker.Cluster hc = structures.clusters().get(h.clusterId);
                double level = (double) h.standing() / Math.max(1, h.needed);
                particles += HotspotParticles.pulse(world, h, hc != null && hc.ruin, level, rng);
            }
            if (h.standing() >= h.needed) {
                h.markCracked();
                plugin.getLogger().info("Decay crack starts " + h.stats());
                continue;
            }
            boolean inside = h.placed() % 2 == 0;
            boolean ok = HotspotSpawner.spawn(world, h, inside, rng);
            if (!ok) ok = HotspotSpawner.spawn(world, h, !inside, rng);
            if (ok) {
                for (Long k : h.signals().keySet()) {
                    if (!seenSignals.contains(k)) {
                        seenSignals.add(k);
                        signalSince.putIfAbsent(k, nowTicks());
                        int[] p = HouseClassifier.unkey(k);
                        plugin.getLogger().info("Decay signal placed at " + p[0] + "," + p[1] + "," + p[2]
                                + " inside=" + inside + " " + h.stats());
                        Block sig = world.getBlockAt(p[0], p[1], p[2]);
                        sig.getWorld().spawnParticle(org.bukkit.Particle.SMOKE, sig.getLocation().add(0.5, 0.5, 0.5),
                                6, 0.3, 0.3, 0.3, 0);
                        sig.getWorld().playSound(sig.getLocation(), org.bukkit.Sound.BLOCK_CAVE_VINES_PLACE, 0.7f, 0.8f);
                    }
                }
            } else {
                h.blockedSpawn();
                plugin.getLogger().info("Decay signal blocked " + h.stats());
                if (h.crackedByBypass()) {
                    h.markCracked();
                    plugin.getLogger().info("Decay crack starts by bypass " + h.stats());
                }
            }
        }
    }

    /** In a ruin, item frames, armor stands and paintings drop their contents and vanish. */
    private void decayEntities(World world, Hotspot h) {
        if (!entitiesEnabled || h.entitiesDecayed()) return;
        StructureTracker.Cluster c = structures.at(h.minX, h.minY, h.minZ);
        if (c == null || !c.ruin) return;
        h.markEntitiesDecayed();
        org.bukkit.util.BoundingBox box = new org.bukkit.util.BoundingBox(
                h.minX, h.minY, h.minZ, h.maxX + 1, h.maxY + 1, h.maxZ + 1);
        for (org.bukkit.entity.Entity e : world.getNearbyEntities(box)) {
            if (e instanceof org.bukkit.entity.ItemFrame f) {
                org.bukkit.inventory.ItemStack item = f.getItem();
                if (!item.getType().isAir()) world.dropItemNaturally(f.getLocation(), item);
                f.remove();
            } else if (e instanceof org.bukkit.entity.ArmorStand a) {
                for (org.bukkit.inventory.ItemStack item : a.getEquipment().getArmorContents()) {
                    if (item != null && !item.getType().isAir()) world.dropItemNaturally(a.getLocation(), item);
                }
                a.remove();
            } else if (e instanceof org.bukkit.entity.Painting p) {
                p.remove();
            }
        }
    }

    /** Breaks blocks that lost the block below them, so nothing floats. */
    private void breakChain(Block broken, int depth) {
        if (depth > 64) return;
        for (org.bukkit.block.BlockFace f : new org.bukkit.block.BlockFace[]{
                org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.NORTH,
                org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST,
                org.bukkit.block.BlockFace.WEST}) {
            Block n = broken.getRelative(f);
            if (n.getType().isAir()) continue;
            String nk = key(n.getWorld().getName(), n.getX(), n.getY(), n.getZ());
            if (!registered.containsKey(nk)) continue;
            boolean supported = n.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid()
                    || n.getType() == Material.VINE || n.getType() == Material.COBWEB;
            if (!supported) {
                registered.remove(nk);
                structures.remove(n.getX(), n.getY(), n.getZ());
                Material was = n.getType();
                if (audit != null) audit.removal(n.getState());
                n.setType(Material.AIR, false);
                if (kindOf(was) >= 0) this.broken++;
                breakChain(n, depth + 1);
            }
        }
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

    /** Client-side crack overlay for damaged house blocks, refreshed every second. */
    private void renderCracks() {
        int sent = 0;
        for (Map.Entry<String, Strain> e : registered.entrySet()) {
            Strain s = e.getValue();
            if (s.damage < 0.05 || sent > 200) continue;
            if (!houseDetection || !houseAt(s.x, s.y, s.z)) continue;
            World w = plugin.getServer().getWorld(s.world);
            if (w == null || w.getPlayers().isEmpty()) continue;
            Block b = w.getBlockAt(s.x, s.y, s.z);
            float progress = (float) Math.min(0.9, Math.max(0.1, s.damage));
            for (org.bukkit.entity.Player p : w.getPlayers()) {
                if (p.getLocation().distanceSquared(b.getLocation()) > 4096) continue;
                p.sendBlockDamage(b.getLocation(), progress, 1_000_000 + s.x * 131 + s.y * 17 + s.z * 7);
                sent++;
                cracksSent++;
            }
        }
        for (Hotspot h : hotspots.values()) {
            if (!h.cracked()) continue;
            World w = plugin.getServer().getWorld(h.world);
            if (w == null || w.getPlayers().isEmpty()) continue;
            int z = (h.minZ + h.maxZ) / 2;
            for (CrackNetwork.Cell cell : h.network) {
                Block b = w.getBlockAt(h.minX + cell.x(), h.minY + cell.y(), z);
                if (b.getType() == Material.AIR) continue;
                float progress = (float) Math.min(0.9, cell.level() / 10.0);
                for (org.bukkit.entity.Player p : w.getPlayers()) {
                    if (p.getLocation().distanceSquared(b.getLocation()) > 4096) continue;
                    p.sendBlockDamage(b.getLocation(), progress,
                            2_000_000 + h.clusterId * 71 + cell.x() * 13 + cell.y());
                    cracksSent++;
                }
            }
        }
    }

    private float rateAt(Block b, int kind) {
        float base = rateAt0(b, kind);
        base *= (float) exposureOf(b);
        StructureTracker.Cluster c = structures.at(b.getX(), b.getY(), b.getZ());
        if (c != null && c.ruin) base *= 0.5f;
        StructureProfile.Kind profile = c == null ? StructureProfile.Kind.DECORATION : c.profile;
        if (!houseDetection || profile == null) profile = StructureProfile.Kind.DECORATION;
        base *= switch (profile) {
            case JUNK -> (float) junkMultiplier;
            case HOUSE -> (float) houseProtection;
            case MONUMENT -> 0.05f;
            case REDSTONE -> 0f;
            case DECORATION -> (float) decorativeProtection;
        };
        return base;
    }

    private static boolean isUtility(String name) {
        return name.contains("BED") || name.contains("CHEST") || name.contains("FURNACE")
                || name.contains("BARREL") || name.contains("CRAFTING_TABLE") || name.contains("ANVIL")
                || name.contains("GRINDSTONE") || name.contains("LOOM") || name.contains("SMITHING")
                || name.contains("STONECUTTER") || name.contains("BREWING") || name.contains("CAULDRON")
                || name.contains("COMPOSTER") || name.contains("JUKEBOX") || name.contains("LECTERN")
                || name.contains("ENCHANTING") || name.contains("BEACON") || name.contains("CONDUIT");
    }

    private static boolean isDecorative(String name) {
        return name.contains("FLOWER_POT") || name.endsWith("_BANNER") || name.endsWith("_CARPET")
                || name.endsWith("_SIGN") || name.endsWith("_BUTTON") || name.endsWith("_PRESSURE_PLATE")
                || name.endsWith("_TORCH") || name.endsWith("LANTERN");
    }

    /** Sky exposure: the topmost block of its column is open; anything below a roof or ground is sheltered. */
    private static final org.bukkit.block.BlockFace[] HORIZONTAL = {
            org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH,
            org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST};

    private static double exposureOf(Block b) {
        World w = b.getWorld();
        int y = b.getY();
        if (w.getHighestBlockYAt(b.getX(), b.getZ()) <= y) return 1.0;
        for (org.bukkit.block.BlockFace f : HORIZONTAL) {
            Block n = b.getRelative(f);
            if (!n.getType().isSolid() && w.getHighestBlockYAt(n.getX(), n.getZ()) <= y) return 1.0;
        }
        return Exposure.factor(b.getLightFromSky());
    }

    /** Spreads the clay over the worst blocks of the crack; returns how many it touched. */
    private int repairWorst(StructureTracker.Cluster c, Block clicked) {
        if (c == null) return 0;
        java.util.List<Strain> strains = new java.util.ArrayList<>();
        for (Long bk : c.blocks.keySet()) {
            int[] p = HouseClassifier.unkey(bk);
            Strain st = registered.get(key(clicked.getWorld().getName(), p[0], p[1], p[2]));
            if (st != null) strains.add(st);
        }
        if (strains.isEmpty()) return 0;
        double[] damage = new double[strains.size()];
        for (int i = 0; i < strains.size(); i++) damage[i] = strains.get(i).damage;
        int[] picks = CrackRepair.worstFirst(damage, repairLevelsPerClay, crackLevelDamage);
        for (int i : picks) strains.get(i).damage = Math.max(0, strains.get(i).damage - crackLevelDamage);
        return picks.length;
    }

    /** Clay is the only repair material: right-click a damaged block with clay in hand. */
    @EventHandler(ignoreCancelled = true)
    public void onRepair(org.bukkit.event.player.PlayerInteractEvent e) {
        if (!enabled || e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        org.bukkit.inventory.ItemStack hand = e.getItem();
        if (hand == null || hand.getType() != Material.CLAY_BALL || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        StructureTracker.Cluster c = structures.at(b.getX(), b.getY(), b.getZ());
        Strain s = registered.get(key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ()));
        if (s == null || s.damage <= 0) return;
        if (c != null && nowTicks() < repairCooldown.getOrDefault(c.id, 0L)) return;
        if (c != null) repairCooldown.put(c.id, nowTicks() + 12L);
        int repairedBlocks = repairWorst(c, b);
        if (repairedBlocks == 0) {
            int area = repairArea(c, b);
            if (area == 0) s.damage = Math.max(0, s.damage - repairPerClay);
        }
        if (hand.getAmount() > 1) hand.setAmount(hand.getAmount() - 1);
        else e.getPlayer().getInventory().setItemInMainHand(null);
        b.getWorld().spawnParticle(org.bukkit.Particle.TRIAL_SPAWNER_DETECTION,
                b.getLocation().add(0.5, 0.5, 0.5), 6, 0.3, 0.3, 0.3, 0);
        b.getWorld().playSound(b.getLocation(), org.bukkit.Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
        if (c != null && c.house) Disrepair.cleanOne(b.getWorld(), c);
        if (c != null && crackCleared(c)) {
            b.getWorld().spawnParticle(org.bukkit.Particle.TRIAL_SPAWNER_DETECTION_OMINOUS,
                    b.getLocation().add(0.5, 0.5, 0.5), 12, 0.4, 0.4, 0.4, 0);
            b.getWorld().playSound(b.getLocation(), org.bukkit.Sound.ENTITY_ELDER_GUARDIAN_HURT, 1.4f, 0.8f);
        }
        repaired++;
        plugin.getLogger().info("Decay repair at " + b.getX() + "," + b.getY() + "," + b.getZ()
                + " damage=" + String.format("%.2f", s.damage));
        e.setCancelled(true);
    }

    /** After the visible crack is clean, the last clay touches the nearby blocks. */
    private int repairArea(StructureTracker.Cluster c, Block clicked) {
        if (c == null) return 0;
        int touched = 0;
        for (Long bk : c.blocks.keySet()) {
            if (touched >= 8) break;
            int[] p = HouseClassifier.unkey(bk);
            Block target = clicked.getWorld().getBlockAt(p[0], p[1], p[2]);
            if (target.getLocation().distanceSquared(clicked.getLocation()) > 9.0) continue;
            Strain st = registered.get(key(clicked.getWorld().getName(), p[0], p[1], p[2]));
            if (st == null || st.damage <= 0) continue;
            st.damage = Math.max(0, st.damage - crackLevelDamage);
            touched++;
        }
        return touched;
    }

    private boolean crackCleared(StructureTracker.Cluster c) {
        for (Long bk : c.blocks.keySet()) {
            int[] p = HouseClassifier.unkey(bk);
            Strain st = registered.get(key(plugin.getServer().getWorlds().get(0).getName(), p[0], p[1], p[2]));
            if (st != null && st.damage >= crackLevelDamage) return false;
        }
        return true;
    }

    /** Test helper: current damage of a registered block, or -1. */
    public double damageAt(int x, int y, int z) {
        World w = plugin.getServer().getWorlds().get(0);
        Strain s = registered.get(key(w.getName(), x, y, z));
        return s == null ? -1 : s.damage;
    }

    private float rateAt0(Block b, int kind) {
        float rate = core == null ? 1.0f : core.decay(b.getBiome(), kind);
        return rate > 0.0f ? rate : 0.0f;
    }

    /** Tries to break; if another plugin cancels, keeps the debt capped at 1.0. */
    private void breakNow(String key, Strain s, Block b, float rate) {
        org.bukkit.block.BlockState before = b.getState();
        breakChain(b, 0);
        if (!b.breakNaturally()) {
            if (s.damage > 1.0) s.damage = 1.0;   // no infinite debt
            return;
        }
        if (audit != null) audit.removal(before);
        StructureTracker.Cluster c = structures.at(s.x, s.y, s.z);
        Hotspot prior = c == null ? null : hotspots.get(c.id);
        if (prior != null && prior.cracked()) {
            hotspots.remove(c.id);
            openHotspot(s, b);
        }
        registered.remove(key);
        structures.remove(s.x, s.y, s.z);
        broken++;
        plugin.getLogger().info("Decay: quebrou " + key + " (" + s.material
                + ", rate=" + rate + ") — " + stats());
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
                    int kind = kindOf(b.getType());
                    if (kind < 0) {
                        if (!b.getType().isSolid()) continue;
                        kind = 3;
                    }
                    Strain imported = new Strain(world.getName(), x, y, z, b.getType(), kind);
                    imported.lastTick = nowTicks();
                    registered.put(key(world.getName(), x, y, z), imported);
                    structures.add(x, y, z);
                    n++;
                }
            }
        }
        for (StructureTracker.Cluster c : new java.util.ArrayList<>(structures.clusters().values())) classify(c, world);
        return "imported=" + n + " clusters=" + structures.clusterCount();
    }

    /** Fast-forward: runs sweeps as if the given number of in-game days passed. */
    public String simulate(int days, int dayMinutes) {
        long sweeps = (long) days * dayMinutes * 60L / Math.max(1, intervalSeconds);
        sweeps = Math.min(sweeps, 10000);
        simulating = true;
        long savedOffset = localOffset;
        try {
            for (long i = 0; i < sweeps; i++) {
                sweep();
                advanceHotspots();
                localOffset += Math.max(20L, intervalSeconds * 20L);
            }
        } finally {
            simulating = false;
            localOffset = savedOffset;
        }
        saveState();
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

    private void saveHotspots(org.bukkit.configuration.file.YamlConfiguration y) {
        for (Hotspot h : hotspots.values()) {
            String path = "hotspots." + h.world + ":" + h.minX + ":" + h.minY + ":" + h.minZ;
            y.set(path + ".maxX", h.maxX);
            y.set(path + ".maxY", h.maxY);
            y.set(path + ".maxZ", h.maxZ);
            y.set(path + ".needed", h.needed);
            y.set(path + ".placed", h.placed());
            y.set(path + ".removed", h.removed());
            y.set(path + ".cracked", h.cracked());
            y.set(path + ".dormant", h.dormantUntil());
            StringBuilder signals = new StringBuilder();
            for (java.util.Map.Entry<Long, Integer> e : h.signals().entrySet()) {
                int[] p = HouseClassifier.unkey(e.getKey());
                signals.append(p[0]).append(',').append(p[1]).append(',')
                        .append(p[2]).append(',').append(e.getValue()).append(';');
            }
            y.set(path + ".signals", signals.toString());
        }
    }

    private void loadHotspots(org.bukkit.configuration.file.YamlConfiguration y) {
        org.bukkit.configuration.ConfigurationSection root = y.getConfigurationSection("hotspots");
        if (root == null) return;
        for (String k : root.getKeys(false)) {
            String[] parts = k.split(":");
            if (parts.length != 4) continue;
            org.bukkit.World world = plugin.getServer().getWorld(parts[0]);
            if (world == null) continue;
            int x = Integer.parseInt(parts[1]), yy = Integer.parseInt(parts[2]), z = Integer.parseInt(parts[3]);
            StructureTracker.Cluster c = structures.at(x, yy, z);
            if (c == null) continue;
            int maxX = root.getInt(k + ".maxX", x), maxY = root.getInt(k + ".maxY", yy), maxZ = root.getInt(k + ".maxZ", z);
            Hotspot h = new Hotspot(parts[0], c, x, yy, z, maxX, maxY, maxZ, root.getInt(k + ".needed", 4));
            h.restoreState(root.getInt(k + ".placed", 0), root.getInt(k + ".removed", 0),
                    root.getBoolean(k + ".cracked", false), root.getLong(k + ".dormant", 0));
            String signals = root.getString(k + ".signals", "");
            if (!signals.isEmpty()) {
                for (String s : signals.split(";")) {
                    String[] p = s.split(",");
                    if (p.length != 4) continue;
                    h.putSignal(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                }
            }
            hotspots.put(h.clusterId, h);
        }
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
                structures.remove(s.x, s.y, s.z);
                pruned++;
            } else {
                int kind = kindOf(b.getType());
                if (kind < 0) kind = 3;
                Strain fresh = new Strain(s.world, s.x, s.y, s.z, b.getType(), kind);
                fresh.lastTick = nowTicks();
                registered.put(key, fresh);
                restored++;
            }
        }
        saveState();
        return "resync restored=" + restored + " pruned=" + pruned + " " + stats()
                + (audit == null ? "" : " " + audit.stats());
    }

    public String stats() {
        return String.format(Locale.ROOT, "registered=%d broken=%d cracks=%d cosmetic=%d repaired=%d particles=%d", registered.size(), broken, cracksSent, cosmeticWear, repaired, particles);
    }

    /** True for solids that decay under the stone profile when no specific kind applies. */
    private static boolean decaysByDefault(Material m) {
        if (!m.isSolid()) return false;
        String n = m.name();
        return !(n.contains("CHEST") || n.contains("FURNACE") || n.contains("BARREL")
                || n.contains("SHULKER") || n.contains("HOPPER") || n.contains("DISPENSER")
                || n.contains("DROPPER") || n.contains("CAULDRON") || n.contains("BED")
                || n.contains("BEACON") || n.contains("SPAWNER") || n.contains("COMMAND")
                || n.contains("BARRIER") || n.contains("STRUCTURE") || n.contains("JIGSAW")
                || n.endsWith("_SIGN") || n.endsWith("_BANNER") || n.endsWith("_CARPET")
                || n.contains("FLOWER_POT") || n.endsWith("_BUTTON") || n.endsWith("_PLATE")
                || n.endsWith("_TORCH") || n.endsWith("_LANTERN") || n.endsWith("_CHAIN"));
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
        if (woodName) {
            for (String suffix : WOOD_SUFFIXES) {
                if (n.endsWith(suffix)) return WOOD;
            }
        }
        if (n.contains("stone") || n.contains("bricks") || n.contains("terracotta")
                || n.contains("sandstone") || n.contains("blackstone") || n.contains("basalt")
                || n.contains("deepslate") || n.equals("cobblestone") || n.equals("mossy_cobblestone")) {
            return 3;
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
        long lastTick;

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
