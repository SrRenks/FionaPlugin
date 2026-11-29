import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;

import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

/**
 * One pass over the registered blocks: advances the debt from the elapsed
 * ticks, applies the per-block policy, wears decorations cosmetically and
 * breaks what reaches 1.0. The module injects the registry, the structure
 * tracker, the biome core, the settings and the callbacks; the engine holds no
 * registry of its own.
 */
final class SweepEngine {

    /** Calls back into the module for state the sweep does not own. */
    interface Hooks {
        void openHotspot(Strain strain, Block block);

        void afterBreak(Strain strain, Block block);

        void auditRemoval(BlockState state);

        void info(String message);

        String stats();
    }

    /**
     * Shared wiring, grouped to keep the constructor readable. Six components
     * exceed the parameter budget on purpose: they are the collaborators of one
     * engine, and the types differ enough that a constructor call stays legible.
     */
    record Wiring(Server server, Map<String, Strain> registry, StructureTracker structures,
                  BiomeService core, DecayCounters counters, Random rng) {
    }

    private static final BlockFace[] HORIZONTAL = {
            BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    private final Server server;
    private final Map<String, Strain> registry;
    private final StructureTracker structures;
    private final BiomeService core;
    private final DecayCounters counters;
    private final Random rng;
    private final Hooks hooks;
    private SweepSettings settings;

    SweepEngine(Wiring wiring, SweepSettings settings, Hooks hooks) {
        this.server = wiring.server();
        this.registry = wiring.registry();
        this.structures = wiring.structures();
        this.core = wiring.core();
        this.counters = wiring.counters();
        this.rng = wiring.rng();
        this.settings = settings;
        this.hooks = hooks;
    }

    /** Replaces the config snapshot; called once from {@code enable()}. */
    void configure(SweepSettings settings) {
        this.settings = settings;
    }

    /** One sweep: settle every live registered block. */
    void sweep(long now) {
        if (registry.isEmpty()) return;
        for (String key : new ArrayList<>(registry.keySet())) {
            Strain s = registry.get(key);
            if (s == null) continue;
            Block b = liveBlock(key, s);
            if (b == null) continue;
            settle(key, s, b, now);
        }
    }

    /** Advances one block's debt; shared by the sweep and the chunk queue. */
    void settle(String key, Strain s, Block b, long now) {
        DecayPolicy.Kind policy = policyKind(b);
        if (policy == DecayPolicy.Kind.NONE) {
            registry.remove(key);
            return;
        }
        if (policy == DecayPolicy.Kind.COSMETIC) {
            if (rng.nextDouble() < settings.cosmeticChance()) cosmeticWear(b);
            return;
        }
        long elapsed = now - s.lastTick;
        if (elapsed <= 0) return;
        s.lastTick = now;
        float rate = rateAt(b, s.kind);
        double before = s.damage;
        s.damage += DecayModule.damageFor(elapsed, settings.intervalSeconds(), settings.damagePerHit(), rate);
        if (before < 0.25 && s.damage >= 0.25) hooks.openHotspot(s, b);
        if (s.damage >= 1.0) breakNow(key, s, b, rate);
    }

    /** Policy for a registered block: redstone exempt, houses structural, decoration cosmetic. */
    DecayPolicy.Kind policyKind(Block b) {
        StructureTracker.Cluster c = structures.at(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        boolean redstone = DecayRegistry.touchesRedstone(b);
        String name = b.getType().name();
        if (redstone && DecayPolicy.isRedstoneMasonry(name)) redstone = false;
        if (redstone && !"protect".equalsIgnoreCase(settings.redstoneMode())
                && c != null && c.logicShare > 0.8) redstone = false;
        if (redstone && "decay".equalsIgnoreCase(settings.redstoneMode())) redstone = false;
        if (redstone && "ruin-only".equalsIgnoreCase(settings.redstoneMode()) && c != null && c.ruin) {
            redstone = false;
        }
        return DecayPolicy.classify(c != null && (c.house || c.wasHouse), redstone, settings.decorativeMode());
    }

    /** Live block from the registry; pruned when y or material differs, unloaded world just delays. */
    private Block liveBlock(String key, Strain s) {
        World w = server.getWorld(s.world);
        if (w == null) return null;
        if (s.y < w.getMinHeight() || s.y >= w.getMaxHeight()) {
            registry.remove(key);
            return null;
        }
        if (!w.isChunkLoaded(s.x >> 4, s.z >> 4)) return null;
        Block b = w.getBlockAt(s.x, s.y, s.z);
        if (b.getType() != s.material) {
            registry.remove(key);
            return null;
        }
        return b;
    }

    private float rateAt(Block b, int kind) {
        float base = rateAt0(b, kind);
        base *= (float) FionaServices.seasons().decayFactor(b.getWorld());
        base *= (float) exposureOf(b);
        StructureTracker.Cluster c = structures.at(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        if (c != null && c.ruin) base *= 0.5f;
        StructureProfile.Kind profile = c == null ? StructureProfile.Kind.DECORATION : c.profile;
        if (!settings.houseDetection() || profile == null) profile = StructureProfile.Kind.DECORATION;
        base *= switch (profile) {
            case JUNK -> (float) settings.junkMultiplier();
            case HOUSE -> (float) settings.houseProtection();
            case MONUMENT -> 0.05f;
            case REDSTONE -> 0f;
            case DECORATION -> (float) settings.decorativeProtection();
        };
        return base;
    }

    /** rate do biome core; negativo/NaN viram 0 (congela em vez de "curar"). */
    private float rateAt0(Block b, int kind) {
        float rate = core == null ? 1.0f : core.decay(b.getBiome(), kind);
        return rate > 0.0f ? rate : 0.0f;
    }

    /**
     * Sky exposure: the topmost block of its column is open; anything below a
     * roof or ground is sheltered.
     */
    private static double exposureOf(Block b) {
        World w = b.getWorld();
        int y = b.getY();
        if (w.getHighestBlockYAt(b.getX(), b.getZ()) <= y) return 1.0;
        for (BlockFace f : HORIZONTAL) {
            Block n = b.getRelative(f);
            if (!n.getType().isSolid() && w.getHighestBlockYAt(n.getX(), n.getZ()) <= y) return 1.0;
        }
        return Exposure.factor(b.getLightFromSky());
    }

    /** Cosmetic wear: vines and cobwebs, never destruction. */
    private void cosmeticWear(Block b) {
        StructureTracker.Cluster c = structures.at(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        int placed = c == null ? 0 : Disrepair.place(b.getWorld(), c, 1, 1);
        if (placed == 0) placed = Disrepair.cosmetic(b.getWorld(), b, rng);
        if (placed > 0) counters.cosmeticWear++;
    }

    /** Tries to break; if another plugin cancels, keeps the debt capped at 1.0. */
    private void breakNow(String key, Strain s, Block b, float rate) {
        BlockState before = b.getState();
        breakChain(b, 0);
        if (!b.breakNaturally()) {
            if (s.damage > 1.0) s.damage = 1.0;
            return;
        }
        hooks.auditRemoval(before);
        hooks.afterBreak(s, b);
        registry.remove(key);
        structures.remove(s.world, s.x, s.y, s.z);
        counters.broken++;
        hooks.info("Decay: quebrou " + key + " (" + s.material
                + ", rate=" + rate + ") — " + hooks.stats());
    }

    /** Breaks blocks that lost the block below them, so nothing floats. */
    private void breakChain(Block broken, int depth) {
        if (depth > 64) return;
        for (BlockFace f : new BlockFace[]{
                BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block n = broken.getRelative(f);
            if (n.getType().isAir()) continue;
            String nk = DecayRegistry.key(n.getWorld().getName(), n.getX(), n.getY(), n.getZ());
            if (!registry.containsKey(nk)) continue;
            boolean supported = n.getRelative(BlockFace.DOWN).getType().isSolid()
                    || n.getType() == Material.VINE || n.getType() == Material.COBWEB;
            if (supported) continue;
            registry.remove(nk);
            structures.remove(n.getWorld().getName(), n.getX(), n.getY(), n.getZ());
            Material was = n.getType();
            hooks.auditRemoval(n.getState());
            n.setType(Material.AIR, false);
            if (DecayRegistry.kindOf(was) >= 0) counters.broken++;
            breakChain(n, depth + 1);
        }
    }
}
