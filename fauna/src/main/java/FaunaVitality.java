import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

/** Day advance, vigor, water, feeding and catch-up for the live herd. */
final class FaunaVitality {
    record Wiring(BiomeService core, FaunaSettings settings, FaunaHerd herd, FaunaClock clock,
                  FaunaCounters counters, Random rng, Consumer<String> log, Runnable save) {
    }

    private final BiomeService core;
    private final FaunaSettings settings;
    private final FaunaHerd herd;
    private final FaunaClock clock;
    private final FaunaCounters counters;
    private final Random rng;
    private final Consumer<String> log;
    private final Runnable save;
    private final FaunaForage forage;

    FaunaVitality(Wiring wiring) {
        this.core = wiring.core();
        this.settings = wiring.settings();
        this.herd = wiring.herd();
        this.clock = wiring.clock();
        this.counters = wiring.counters();
        this.rng = wiring.rng();
        this.log = wiring.log();
        this.save = wiring.save();
        this.forage = new FaunaForage(clock);
    }

    FaunaAnimal newAnimal() {
        FaunaAnimal a = new FaunaAnimal();
        a.lastDay = clock.nowDay();
        a.appetite = 0.50 + rng.nextDouble() * 0.30;
        a.greedy = rng.nextDouble() < 0.20;
        return a;
    }

    /** Advances every loaded animal; returns true when at least one day passed. */
    boolean tickEntities(long day) {
        boolean advanced = false;
        for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
            if (!FaunaTypes.isManaged(e.getType())) continue;
            FaunaAnimal a = herd.animals.computeIfAbsent(e.getUniqueId(), key -> newAnimal());
            long ms = System.currentTimeMillis();
            if (ms - a.waterChecked > settings.waterTtlMs) { a.hasWater = checkWater(e); a.waterChecked = ms; }
            a.variant = FaunaVariants.variantOf(e);
            if (a.pen == null) a.pen = nearestPen(e);
            else {
                Location penLoc = FaunaPositions.str2loc(a.pen);
                if (penLoc == null || penLoc.distanceSquared(e.getLocation()) > 64) a.pen = nearestPen(e);
            }
            if (a.pen != null && a.satiety < 0.5 && e instanceof Mob mob) {
                Location penLoc = FaunaPositions.str2loc(a.pen);
                if (penLoc != null && penLoc.distanceSquared(e.getLocation()) > 4.0)
                    mob.getPathfinder().moveTo(feedingSpot(penLoc), 1.2);
            }
            if (a.pen != null) e.setPersistent(true);
            a.world = w.getName();
            a.bx = e.getLocation().getBlockX();
            a.by = e.getLocation().getBlockY();
            a.bz = e.getLocation().getBlockZ();
            a.region = FaunaPositions.regionKey(e.getLocation());
            a.px = e.getLocation().getX(); a.pz = e.getLocation().getZ();
            a.vApt = core.loaded("fauna")
                    ? core.aptitude("fauna", e.getWorld().getBiome(e.getLocation()),
                        "minecraft:" + e.getType().getKey().getKey(), a.variant)
                    : 1.0;
            long days = day - a.lastDay;
            if (days <= 0) continue;
            if (days > settings.maxCatchDays) days = settings.maxCatchDays;
            for (long i = 0; i < days; i++) advanceDay(a);
            a.lastDay = day;
            advanced = true;
            if (settings.deathEnabled && a.vigor <= 0.2) {
                e.damage(settings.deathDamage);
                log.accept("{\"ev\":\"neglect_death\",\"type\":\"" + e.getType() + "\"}");
            }
            if (a.vigorPing) {
                a.vigorPing = false;
                w.spawnParticle(Particle.WAX_ON, e.getLocation().add(0, 1, 0),
                        5, 0.3, 0.3, 0.3, 0);
            }
        }
        return advanced;
    }

    void advanceDay(FaunaAnimal a) {
        double foliage = forage.foliage(a);
        double food = forage.food(a);
        a.satiety = Math.max(0, a.satiety - 0.2);
        a.hydration = Math.max(0, a.hydration - 0.2);
        a.saturation = Math.max(0, a.saturation - 0.1);
        if (a.satiety < 0.5) {
            if (rng.nextDouble() >= a.appetite) { counters.eatSkip++; }
            else if (!consumeMeal(a)) {
                if (FaunaForage.grazes(food, rng.nextDouble())) {
                    a.satiety = 1.0;
                    a.saturation = Math.min(1.0, a.saturation + 0.4);
                    counters.grazes++;
                    log.accept("{\"ev\":\"graze\",\"food\":" + String.format("%.2f", food) + "}");
                } else counters.eatNoStock++;
            } else {
                a.satiety = 1.0;
                a.saturation = Math.min(1.0, a.saturation + 0.4);
                counters.meals++;
                if (a.greedy && rng.nextDouble() < 0.35) { if (consumeMeal(a)) counters.meals++; }
            }
        }
        if (a.hasWater && rng.nextDouble() < 0.85) a.hydration = 1.0;
        if (rng.nextDouble() < 0.06) { a.vigor = Math.max(0.2, a.vigor - 0.02); return; }
        if (a.satiety >= 0.25 && a.hydration >= 0.25) {
            double before = a.vigor;
            a.vigor = Math.min(1.0, a.vigor + 0.2 * (0.75 + rng.nextDouble() * 0.5)
                    * (0.7 + 0.3 * a.vApt) * FaunaForage.vigorMultiplier(foliage));
            if (before < 0.8 && a.vigor >= 0.8) a.vigorPing = true;
        } else a.vigor = Math.max(0.2, a.vigor - 0.04);
    }

    private boolean consumeMeal(FaunaAnimal a) {
        if (a.pen == null) return false;
        Location penLoc = FaunaPositions.str2loc(a.pen);
        if (penLoc == null) return false;
        Block b = penLoc.getBlock();
        if (b.getType() != Material.COMPOSTER) { herd.pens.remove(a.pen); a.pen = null; return false; }
        if (!nearPen(a, penLoc)) return false;
        if (!(b.getBlockData() instanceof Levelled c) || c.getLevel() <= 0) return false;
        c.setLevel(c.getLevel() - 1);
        b.setBlockData(c, false);
        b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER,
                b.getLocation().add(0.5, 0.8, 0.5), 4, 0.35, 0.25, 0.35, 0.0);
        b.getWorld().playSound(b.getLocation(), org.bukkit.Sound.ENTITY_GENERIC_EAT, 0.7f, 1.1f);
        log.accept("{\"ev\":\"meal\",\"level\":" + c.getLevel() + "}");
        return true;
    }

    /** A standable free block beside the composter, not the composter itself. */
    private static Location feedingSpot(Location pen) {
        Block base = pen.getBlock();
        for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST}) {
            Block side = base.getRelative(face);
            if (side.getType().isAir() && side.getRelative(BlockFace.DOWN).getType().isSolid()) {
                return side.getLocation().add(0.5, 0, 0.5);
            }
        }
        return pen.clone().add(0.5, 0, 1.5);
    }

    private static boolean nearPen(FaunaAnimal a, Location pen) {
        if (a.world == null) return true;
        return FaunaFeeding.near(a.bx, a.by, a.bz, pen.getBlockX(), pen.getBlockY(), pen.getBlockZ());
    }

    String nearestPen(LivingEntity e) {
        for (String p : herd.pens) {
            Location l = FaunaPositions.str2loc(p);
            if (l != null && l.getWorld().equals(e.getWorld())
                    && l.distanceSquared(e.getLocation()) <= 64) return p;
        }
        return null;
    }

    boolean checkWater(LivingEntity e) {
        Location eye = e.getEyeLocation();
        int r = (int) Math.ceil(settings.waterRadius);
        for (int dx = -r; dx <= r; dx++)
            for (int dy = -2; dy <= 2; dy++)
                for (int dz = -r; dz <= r; dz++) {
                    Location l = eye.clone().add(dx, dy, dz);
                    if (!e.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
                    Block b = l.getBlock();
                    if (b.getType() != Material.WATER) continue;
                    if (b.getRelative(BlockFace.UP).getType().isSolid()) continue;
                    if (!settings.waterLineOfSight) return true;
                    Vector dir = b.getLocation().add(0.5, 0.5, 0.5).toVector().subtract(eye.toVector());
                    double dist = dir.length();
                    if (dist > settings.waterRadius) continue;
                    RayTraceResult res = e.getWorld().rayTraceBlocks(eye, dir.normalize(), dist,
                            FluidCollisionMode.SOURCE_ONLY, false);
                    if (res == null || res.getHitBlock() == null) return true;
                    if (res.getHitBlock().getType() == Material.WATER) return true;
                }
        return false;
    }

    Location refLocation(World world) {
        Player p = world.getPlayers().stream().findFirst().orElse(null);
        return p != null ? p.getLocation() : world.getSpawnLocation();
    }

    void onChunkLoad(ChunkLoadEvent e) {
        for (var ent : e.getChunk().getEntities()) {
            if (ent instanceof LivingEntity le && FaunaTypes.isManaged(le.getType())
                    && herd.animals.containsKey(le.getUniqueId())) herd.catchupQueue.add(le);
        }
    }

    void drainCatchup() {
        boolean advanced = false;
        long day = clock.nowDay();
        for (int i = 0; i < settings.catchupPerTick && !herd.catchupQueue.isEmpty(); i++) {
            LivingEntity le = herd.catchupQueue.poll();
            if (le == null || !le.isValid()) continue;
            FaunaAnimal a = herd.animals.get(le.getUniqueId());
            if (a == null) continue;
            a.world = le.getWorld().getName();
            a.bx = le.getLocation().getBlockX();
            a.by = le.getLocation().getBlockY();
            a.bz = le.getLocation().getBlockZ();
            a.px = le.getLocation().getX(); a.pz = le.getLocation().getZ();
            long days = day - a.lastDay;
            if (days <= 0) continue;
            if (days > settings.maxCatchDays) days = settings.maxCatchDays;
            a.hasWater = checkWater(le);
            if (a.pen == null) a.pen = nearestPen(le);
            if (a.pen != null) le.setPersistent(true);
            for (long d = 0; d < days; d++) advanceDay(a);
            a.lastDay = day;
            log.accept("{\"ev\":\"catchup_queue\",\"days\":" + days + ",\"fat\":" + a.vigor + "}");
            advanced = true;
        }
        if (advanced && herd.catchupQueue.isEmpty()) save.run();
    }
}
