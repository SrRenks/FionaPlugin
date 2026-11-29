import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Hotspot lifecycle: a structure that crosses 25% debt opens a hotspot, warns
 * with vines and cobwebs, loses or expires signals, decays entities in ruins
 * and starts the crack when the warning is ignored. After a rupture the same
 * cluster gets a new hotspot.
 */
final class HotspotService {

    /** Collaborators the service does not own. */
    record Wiring(Server server, StructureTracker structures, DecayCounters counters, Random rng) {
    }

    /** State and decisions that stay in the module. */
    interface Hooks {
        DecayPolicy.Kind policy(Block block);

        long nowTicks();

        boolean simulating();

        void refreshRuins();

        void info(String message);
    }

    private final Server server;
    private final StructureTracker structures;
    private final DecayCounters counters;
    private final Random rng;
    private final Hooks hooks;
    private final Map<Integer, Hotspot> hotspots = new HashMap<>();
    private final Set<Long> seenSignals = new HashSet<>();
    private final Map<Long, Long> signalSince = new HashMap<>();
    private final Map<Integer, Integer> hotspotGen = new HashMap<>();
    private long signalTtlTicks = 6000L;
    private boolean particlesEnabled = true;
    private boolean entitiesEnabled = true;

    HotspotService(Wiring wiring, Hooks hooks) {
        this.server = wiring.server();
        this.structures = wiring.structures();
        this.counters = wiring.counters();
        this.rng = wiring.rng();
        this.hooks = hooks;
    }

    void configure(long ttlTicks, boolean particles, boolean entities) {
        this.signalTtlTicks = ttlTicks;
        this.particlesEnabled = particles;
        this.entitiesEnabled = entities;
    }

    Collection<Hotspot> all() {
        return hotspots.values();
    }

    void add(Hotspot hotspot) {
        hotspots.put(hotspot.clusterId, hotspot);
    }

    /** Damage crossing 25% opens a hotspot: special signals warn of the coming crack. */
    void open(Strain s, Block b) {
        DecayPolicy.Kind policy = hooks.policy(b);
        if (policy == DecayPolicy.Kind.NONE || policy == DecayPolicy.Kind.COSMETIC) return;
        StructureTracker.Cluster c = structures.at(s.world, s.x, s.y, s.z);
        if (c == null) return;
        if (hotspots.containsKey(c.id)) return;
        int needed = Math.max(4, Math.min(20, c.volume() / 24));
        int gen = hotspotGen.merge(c.id, 1, Integer::sum);
        Hotspot h = new Hotspot(b.getWorld().getName(), c, c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ, needed, gen);
        hotspots.put(c.id, h);
        hooks.info("Decay hotspot at " + c.minX + "," + c.minY + "," + c.minZ + " needed=" + needed);
    }

    /** After a rupture, a cracked hotspot reopens on another part of the same cluster. */
    void afterBreak(Strain s, Block b) {
        StructureTracker.Cluster c = structures.at(s.world, s.x, s.y, s.z);
        Hotspot prior = c == null ? null : hotspots.get(c.id);
        if (prior != null && prior.cracked()) {
            for (Long k : new ArrayList<>(prior.signals().keySet())) prune(k);
            hotspots.remove(c.id);
            open(s, b);
        }
    }

    /** Spawns one warning signal per pass; signals inside and outside alternate. */
    void advance() {
        hooks.refreshRuins();
        for (Hotspot h : new ArrayList<>(hotspots.values())) {
            World world = server.getWorld(h.world);
            if (world == null) continue;
            if (h.cracked() || h.closed()) continue;
            expireSignals(h, world);
            if (!h.cracked() && h.standing() == 0 && h.dormantUntil() > 0) {
                if (hooks.simulating() || hooks.nowTicks() >= h.dormantUntil()) h.clearDormancy();
                else continue;
            }
            decayEntities(world, h);
            pulse(world, h);
            if (h.standing() >= h.needed) {
                h.markCracked();
                hooks.info("Decay crack starts " + h.stats());
                continue;
            }
            warn(world, h);
        }
    }

    /** A signal that vanished without a player is lost; an old one expires. */
    private void expireSignals(Hotspot h, World world) {
        for (Long k : new ArrayList<>(h.signals().keySet())) {
            int[] p = HouseClassifier.unkey(k);
            Block b = world.getBlockAt(p[0], p[1], p[2]);
            if (b.getType() != Material.VINE && b.getType() != Material.COBWEB) {
                h.lostWithoutPlayer(p[0], p[1], p[2]);
                prune(k);
                hooks.info("Decay signal lost without a player at " + p[0] + "," + p[1] + "," + p[2]);
            } else if (signalTtlTicks > 0) {
                long since = signalSince.computeIfAbsent(k, x -> hooks.nowTicks());
                if (hooks.nowTicks() - since > signalTtlTicks) {
                    b.setType(Material.AIR, false);
                    h.lostWithoutPlayer(p[0], p[1], p[2]);
                    prune(k);
                    hooks.info("Decay signal expired at " + p[0] + "," + p[1] + "," + p[2]);
                }
            }
        }
    }

    private void pulse(World world, Hotspot h) {
        if (!particlesEnabled) return;
        StructureTracker.Cluster hc = structures.clusters().get(h.clusterId);
        double level = (double) h.standing() / Math.max(1, h.needed);
        counters.particles += HotspotParticles.pulse(world, h, hc != null && hc.ruin, level, rng);
    }

    /** Tries the planned side first, then the other; three blocked spots crack anyway. */
    private void warn(World world, Hotspot h) {
        boolean inside = h.placed() % 2 == 0;
        boolean ok = HotspotSpawner.spawn(world, h, inside, rng);
        if (!ok) ok = HotspotSpawner.spawn(world, h, !inside, rng);
        if (ok) {
            markPlacedSignals(h, world, inside);
            return;
        }
        h.blockedSpawn();
        hooks.info("Decay signal blocked " + h.stats());
        if (h.crackedByBypass()) {
            h.markCracked();
            hooks.info("Decay crack starts by bypass " + h.stats());
        }
    }

    /** Logs and puffs only the signals added by this pass. */
    private void markPlacedSignals(Hotspot h, World world, boolean inside) {
        for (Long k : h.signals().keySet()) {
            if (seenSignals.contains(k)) continue;
            seenSignals.add(k);
            signalSince.putIfAbsent(k, hooks.nowTicks());
            int[] p = HouseClassifier.unkey(k);
            hooks.info("Decay signal placed at " + p[0] + "," + p[1] + "," + p[2]
                    + " inside=" + inside + " " + h.stats());
            Block sig = world.getBlockAt(p[0], p[1], p[2]);
            sig.getWorld().spawnParticle(Particle.SMOKE, sig.getLocation().add(0.5, 0.5, 0.5),
                    6, 0.3, 0.3, 0.3, 0);
            sig.getWorld().playSound(sig.getLocation(), Sound.BLOCK_CAVE_VINES_PLACE, 0.7f, 0.8f);
        }
    }

    /** Signal removed by a player: feedback, counters and a closed hotspot check. */
    boolean removeByPlayer(Player player, Block b) {
        for (Hotspot h : hotspots.values()) {
            if (!h.removeByPlayer(b.getX(), b.getY(), b.getZ())) continue;
            prune(Hotspot.key(b.getX(), b.getY(), b.getZ()));
            if (player != null) {
                player.sendActionBar(net.kyori.adventure.text.Component.text(
                        "Sinal removido " + h.standing() + "/" + h.needed));
            }
            b.getWorld().spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 0.5, 0.5),
                    6, 0.3, 0.3, 0.3, 0);
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_CAVE_VINES_BREAK, 0.7f, 1.0f);
            hooks.info("Decay signal removed " + h.stats());
            if (h.closed()) hooks.info("Decay hotspot resolved " + h.stats());
            return true;
        }
        return false;
    }

    /** Special vines and cobwebs cannot be pushed: a piston clock would launder the counter. */
    boolean movesSignal(java.util.List<Block> blocks) {
        for (Block b : blocks) {
            for (Hotspot h : hotspots.values()) {
                if (h.signals().containsKey(Hotspot.key(b.getX(), b.getY(), b.getZ()))) return true;
            }
        }
        return false;
    }

    /** A signal removed by a piston or explosion counts as lost. */
    void lostSignal(int x, int y, int z) {
        for (Hotspot h : hotspots.values()) h.lostWithoutPlayer(x, y, z);
        prune(Hotspot.key(x, y, z));
    }

    /** Drops the bookkeeping of a signal that no longer exists. */
    private void prune(long key) {
        seenSignals.remove(key);
        signalSince.remove(key);
    }

    /** In a ruin, item frames, armor stands and paintings drop their contents and vanish. */
    private void decayEntities(World world, Hotspot h) {
        if (!entitiesEnabled || h.entitiesDecayed()) return;
        StructureTracker.Cluster c = structures.at(h.world, h.minX, h.minY, h.minZ);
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
}
