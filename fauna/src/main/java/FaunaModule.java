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
    private static final class Animal {
        double satiety = 0.6, hydration = 0.6, vigor = 0.2, saturation = 0.0;
        long lastDay;
        long waterChecked;
        boolean hasWater;
        String pen;
        double appetite = 0.65;
        boolean vigorPing;
        double px, pz;
        String variant = "temperate";
        double vApt = 1.0;
        boolean greedy;
        long region = Long.MIN_VALUE;
    }
    private static final Set<EntityType> MANAGED = EnumSet.of(
            EntityType.PIG, EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.RABBIT,
            EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.HOGLIN);
    private static final int REGION = 256;
    private static final TagKey<Biome> TAG_WARM =
            TagKey.create(RegistryKey.BIOME, "minecraft:spawns_warm_variant_farm_animals");
    private static final TagKey<Biome> TAG_COLD =
            TagKey.create(RegistryKey.BIOME, "minecraft:spawns_cold_variant_farm_animals");

    private final Map<UUID, Animal> animals = new HashMap<>();
    private final Set<String> pens = new HashSet<>();
    private final Set<Long> seeded = new HashSet<>();
    private final Map<String, Long> penLastBreed = new HashMap<>();
    private final Queue<LivingEntity> catchupQueue = new ArrayDeque<>();
    private final Random rng = new Random();
    private long dayMillis, respawnMs, lastSpawn = 0, lastWantDay = -1, simBaseDay = 0, simOffset = 0, daySeconds = 20;
    private int k = 20, maxCatchDays = 30, catchupPerTick = 50, penMax = 12;
    private int maxPerChunk = 8;
    private boolean deathEnabled = false;
    private double deathDamage = 4.0;
    private double penBreedChance = 0.04;
    private double minFat = 0.5, costFat = 0.3, waterRadius = 8;
    private long waterTtlMs = 60000;
    private long fillOk = 0, fillFail = 0, eatSkip = 0, eatNoStock = 0, mealsTotal = 0;
    private boolean waterLineOfSight = false;
    private boolean requiresFat = true, ticking = true;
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
        daySeconds = Math.max(1, plugin.getConfig().getLong("day-seconds", 20));
        dayMillis = daySeconds * 1000L;
        respawnMs = plugin.getConfig().getLong("respawn-seconds", 90) * 1000L;
        k = plugin.getConfig().getInt("k", 20);
        requiresFat = plugin.getConfig().getBoolean("breeding.requires-fat", true);
        minFat = plugin.getConfig().getDouble("breeding.min-vigor", plugin.getConfig().getDouble("breeding.min-fat", 0.5));
        costFat = plugin.getConfig().getDouble("breeding.cost-vigor", plugin.getConfig().getDouble("breeding.cost-fat", 0.3));
        maxCatchDays = plugin.getConfig().getInt("catchup.max-days", 30);
        maxPerChunk = plugin.getConfig().getInt("spawn.max-per-chunk", 8);
        deathEnabled = plugin.getConfig().getBoolean("death.enabled", false);
        deathDamage = plugin.getConfig().getDouble("death.damage", 4.0);
        catchupPerTick = plugin.getConfig().getInt("catchup.per-tick", 50);
        penMax = plugin.getConfig().getInt("pen.max-animals", 12);
        penBreedChance = plugin.getConfig().getDouble("pen.breed-chance", 0.04);
        waterRadius = plugin.getConfig().getDouble("water.radius", 8);
        waterTtlMs = Math.max(1000, plugin.getConfig().getLong("water.interval-seconds", 60) * 1000L);
        waterLineOfSight = plugin.getConfig().getBoolean("water.line-of-sight", false);
        world = plugin.getServer().getWorlds().get(0);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        loadState();
        simOffset = 0;
        new BukkitRunnable() { @Override public void run() { tick(); } }.runTaskTimer(plugin, 20L, 20L);
        new BukkitRunnable() { @Override public void run() { saveState(); } }.runTaskTimer(plugin, 600L, 600L);
        new BukkitRunnable() { @Override public void run() { drainCatchup(); } }.runTaskTimer(plugin, 1L, 1L);
        plugin.getLogger().info("Fauna v4: K=" + k + " day=" + dayMillis + "ms catchup=" + maxCatchDays + "d");
    }

    @Override
    public void disable() {
        saveState();
    }

    private long nowDay() { return simBaseDay + (FionaServices.clock().ticks() + simOffset) / (20L * daySeconds); }

    private String nativeVariant(Location loc) {
        Biome biome = loc.getWorld().getBiome(loc);
        Registry<Biome> reg = Bukkit.getRegistry(Biome.class);
        boolean warm = reg.getTagValues(TAG_WARM).contains(biome);
        boolean cold = reg.getTagValues(TAG_COLD).contains(biome);
        if (warm && !cold) return "warm";
        if (cold && !warm) return "cold";
        return "temperate";
    }

    private static String variantOf(LivingEntity e) {
        if (e instanceof Pig p) return p.getVariant().getKey().getKey();
        if (e instanceof Cow c) return c.getVariant().getKey().getKey();
        if (e instanceof Chicken ch) return ch.getVariant().getKey().getKey();
        return "temperate";
    }

    private static int variantOrder(String v) {
        return switch (v) {
            case "warm" -> 1;
            case "cold" -> 2;
            default -> 0;
        };
    }

    private Animal newAnimal() {
        Animal a = new Animal();
        a.lastDay = nowDay();
        a.appetite = 0.50 + rng.nextDouble() * 0.30;   // 0,50 a 0,80
        a.greedy = rng.nextDouble() < 0.20;            // 20% gulosos
        return a;
    }

    private boolean isManaged(EntityType t) { return MANAGED.contains(t); }

    private static long regionKey(Location l) {
        return (Math.floorDiv(l.getBlockX(), REGION) << 32) ^ (Math.floorDiv(l.getBlockZ(), REGION) & 0xffffffffL);
    }

    private Location refLocation() {
        Player p = world.getPlayers().stream().findFirst().orElse(null);
        return p != null ? p.getLocation() : world.getSpawnLocation();
    }

    @EventHandler(ignoreCancelled = true)
    public void onNaturalSpawn(CreatureSpawnEvent e) {
        if (!isManaged(e.getEntityType())) return;
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL
                && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CHUNK_GEN) return;
        e.setCancelled(true);
    }

    // ---------- day / vigor ----------
    @Override
    public void tick() {
        if (!ticking) return;
        long day = nowDay();
        boolean advanced = false;
        for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
            if (!isManaged(e.getType())) continue;
            Animal a = animals.computeIfAbsent(e.getUniqueId(), key -> newAnimal());
            long ms = System.currentTimeMillis();
            if (ms - a.waterChecked > waterTtlMs) { a.hasWater = checkWater(e); a.waterChecked = ms; }
            a.variant = variantOf(e);
            if (a.pen == null) a.pen = nearestPen(e);
            else {
                Location penLoc = str2loc(a.pen);
                if (penLoc == null || penLoc.distanceSquared(e.getLocation()) > 64) a.pen = nearestPen(e);
            }
            if (a.pen != null && a.satiety < 0.5 && e instanceof Mob mob) {
                Location penLoc = str2loc(a.pen);
                if (penLoc != null && penLoc.distanceSquared(e.getLocation()) > 9)
                    mob.getPathfinder().moveTo(penLoc, 1.2);
            }
            if (a.pen != null) e.setPersistent(true);
            a.region = regionKey(e.getLocation());
            a.px = e.getLocation().getX(); a.pz = e.getLocation().getZ();
            a.vApt = biomeCore.loaded("fauna")
                    ? biomeCore.aptitude("fauna", e.getWorld().getBiome(e.getLocation()),
                        "minecraft:" + e.getType().getKey().getKey(), a.variant)
                    : 1.0;
            long days = day - a.lastDay;
            if (days <= 0) continue;
            if (days > maxCatchDays) days = maxCatchDays;
            for (long i = 0; i < days; i++) advanceDay(a);
            a.lastDay = day;
            advanced = true;
            if (deathEnabled && a.vigor <= 0.2) {
                e.damage(deathDamage);
                log("{\"ev\":\"neglect_death\",\"type\":\"" + e.getType() + "\"}");
            }
            if (a.vigorPing) {
                a.vigorPing = false;
                w.spawnParticle(org.bukkit.Particle.WAX_ON, e.getLocation().add(0, 1, 0),
                        5, 0.3, 0.3, 0.3, 0);
            }
        }
        if (day != lastWantDay) { lastWantDay = day; manageSpawn(); }
        if (advanced) { penBreedingSince(); saveState(); }
        // guarda: composteiro nunca fica em 8 (bone meal); 8 vira 7
        for (String pk : pens) {
            Location penLoc = str2loc(pk);
            if (penLoc == null || penLoc.getBlock().getType() != Material.COMPOSTER) continue;
            if (penLoc.getBlock().getBlockData() instanceof Levelled lev && lev.getLevel() >= 8) {
                lev.setLevel(7);
                penLoc.getBlock().setBlockData(lev, false);
                log("{\"ev\":\"bonemeal_blocked\"}");
            }
        }
    }

    private void penBreedingSince() {
        for (String pen : pens) {
            long last = penLastBreed.getOrDefault(pen, nowDay());
            long days = Math.min(30, nowDay() - last);
            if (days <= 0) continue;
            penLastBreed.put(pen, nowDay());
            penBreeding(pen, (int) days);
        }
    }

    private void penBreeding(String penOnly, int days) {
        for (int d = 0; d < days; d++) {
            for (String pen : pens) {
                if (penOnly != null && !pen.equals(penOnly)) continue;
                Location penLoc = str2loc(pen);
                if (penLoc == null) continue;
                List<UUID> fat = new ArrayList<>();
                int herdCount = 0;
                for (Entity ent : penLoc.getWorld().getNearbyEntities(penLoc, 16, 8, 16)) {
                    if (ent instanceof LivingEntity le && isManaged(le.getType())) herdCount++;
                }
                Set<UUID> loadedIds = new HashSet<>();
                for (Entity ent : penLoc.getWorld().getNearbyEntities(penLoc, 16, 8, 16))
                    if (ent instanceof LivingEntity le) loadedIds.add(le.getUniqueId());
                for (Map.Entry<UUID, Animal> en : animals.entrySet()) {
                    if (pen.equals(en.getValue().pen) && !loadedIds.contains(en.getKey())) herdCount++;
                }
                for (Map.Entry<UUID, Animal> en : animals.entrySet()) {
                    if (!pen.equals(en.getValue().pen)) continue;
                    if (en.getValue().vigor >= 0.6) fat.add(en.getKey());
                }
                if (herdCount >= penMax) continue;
                int pairs = fat.size() / 2;
                if (pairs <= 0) continue;
                double vApt = 1.0;
                if (biomeCore.loaded("fauna")) {
                    Biome penBiome = penLoc.getWorld().getBiome(penLoc);
                    String bestVariant = nativeVariant(penLoc);
                    vApt = biomeCore.aptitude("fauna", penBiome, "minecraft:pig", bestVariant);
                }
                if (rng.nextDouble() >= pairs * penBreedChance * vApt) continue;
                fat.sort((x, y) -> Double.compare(animals.get(y).vigor, animals.get(x).vigor));
                Animal p1 = animals.get(fat.get(0)), p2 = animals.get(fat.get(1));
                p1.vigor = Math.max(0.2, p1.vigor - 0.3);
                p2.vigor = Math.max(0.2, p2.vigor - 0.3);
                Entity baby = penLoc.getWorld().spawnEntity(penLoc.clone().add(rng.nextDouble() * 2 - 1, 1, rng.nextDouble() * 2 - 1), EntityType.PIG);
                Animal na = newAnimal();
                animals.put(baby.getUniqueId(), na);
                na.pen = pen;
                na.region = regionKey(baby.getLocation());
                log("{\"ev\":\"pen_breed\",\"pen\":\"" + pen + "\",\"herd\":" + herdCount + "}");
            }
        }
    }

    private void advanceDay(Animal a) {
        a.satiety = Math.max(0, a.satiety - 0.2);
        a.hydration = Math.max(0, a.hydration - 0.2);
        a.saturation = Math.max(0, a.saturation - 0.1);
        if (a.satiety < 0.5) {
            if (rng.nextDouble() >= a.appetite) { eatSkip++; }
            else if (!consumeMeal(a)) { eatNoStock++; }
            else {
                a.satiety = 1.0;
                a.saturation = Math.min(1.0, a.saturation + 0.4);
                mealsTotal++;
                if (a.greedy && rng.nextDouble() < 0.35) { if (consumeMeal(a)) mealsTotal++; }
            }
        }
        if (a.hasWater && rng.nextDouble() < 0.85) a.hydration = 1.0;
        if (rng.nextDouble() < 0.06) { a.vigor = Math.max(0.2, a.vigor - 0.02); return; }
        if (a.satiety >= 0.25 && a.hydration >= 0.25) {
            double before = a.vigor;
            a.vigor = Math.min(1.0, a.vigor + 0.2 * (0.75 + rng.nextDouble() * 0.5) * (0.7 + 0.3 * a.vApt));
            if (before < 0.8 && a.vigor >= 0.8) a.vigorPing = true;
        } else a.vigor = Math.max(0.2, a.vigor - 0.04);
    }

    private boolean consumeMeal(Animal a) {
        if (a.pen == null) return false;
        Location penLoc = str2loc(a.pen);
        if (penLoc == null) return false;
        Block b = penLoc.getBlock();
        if (b.getType() != Material.COMPOSTER) { pens.remove(a.pen); a.pen = null; return false; }
        if (!(b.getBlockData() instanceof Levelled c) || c.getLevel() <= 0) return false;
        c.setLevel(c.getLevel() - 1);
        b.setBlockData(c, false);
        b.getWorld().spawnParticle(org.bukkit.Particle.HAPPY_VILLAGER,
                b.getLocation().add(0.5, 0.8, 0.5), 4, 0.35, 0.25, 0.35, 0.0);
        b.getWorld().playSound(b.getLocation(), org.bukkit.Sound.ENTITY_GENERIC_EAT, 0.7f, 1.1f);
        log("{\"ev\":\"meal\",\"level\":" + c.getLevel() + "}");
        return true;
    }

    private String nearestPen(LivingEntity e) {
        for (String p : pens) {
            Location l = str2loc(p);
            if (l != null && l.getWorld().equals(e.getWorld())
                    && l.distanceSquared(e.getLocation()) <= 64) return p;
        }
        return null;
    }

    private boolean checkWater(LivingEntity e) {
        Location eye = e.getEyeLocation();
        int r = (int) Math.ceil(waterRadius);
        for (int dx = -r; dx <= r; dx++)
            for (int dy = -2; dy <= 2; dy++)
                for (int dz = -r; dz <= r; dz++) {
                    Location l = eye.clone().add(dx, dy, dz);
                    if (!world.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
                    Block b = l.getBlock();
                    if (b.getType() != Material.WATER) continue;
                    if (b.getRelative(BlockFace.UP).getType().isSolid()) continue;
                    if (!waterLineOfSight) return true;
                    Vector dir = b.getLocation().add(0.5, 0.5, 0.5).toVector().subtract(eye.toVector());
                    double dist = dir.length();
                    if (dist > waterRadius) continue;
                    RayTraceResult res = e.getWorld().rayTraceBlocks(eye, dir.normalize(), dist,
                            FluidCollisionMode.SOURCE_ONLY, false);
                    if (res == null || res.getHitBlock() == null) return true;
                    if (res.getHitBlock().getType() == Material.WATER) return true;
                }
        return false;
    }

    // ---------- spawn ----------
    private void manageSpawn() {
        long key = regionKey(refLocation());
        if (!seeded.contains(key)) {
            seeded.add(key);
            for (int i = 0; i < k; i++) spawnIn(key);
            lastSpawn = System.currentTimeMillis();
            log("{\"ev\":\"seed\",\"region\":" + key + ",\"k\":" + k + "}");
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastSpawn < respawnMs) return;
        if (countIn(key) >= k) return;
        spawnIn(key);
        lastSpawn = now;
    }

    private int chunkCount(Location loc) {
        int n = 0;
        for (Entity e : loc.getWorld().getChunkAt(loc).getEntities()) {
            if (e instanceof LivingEntity le && isManaged(le.getType())) n++;
        }
        return n;
    }

    private int countIn(long key) {
        Set<UUID> loaded = new HashSet<>();
        int n = 0;
        for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
            if (!isManaged(e.getType())) continue;
            loaded.add(e.getUniqueId());
            if (w.equals(world) && regionKey(e.getLocation()) == key) n++;
        }
        for (Map.Entry<UUID, Animal> en : animals.entrySet())
            if (en.getValue().pen != null && en.getValue().region == key && !loaded.contains(en.getKey())) n++;
        return n;
    }

    private void spawnIn(long key) {
        int x = (int) (key >> 32) * REGION + rng.nextInt(REGION);
        int z = (int) (key & 0xffffffffL) * REGION + rng.nextInt(REGION);
        int y = world.getHighestBlockYAt(x, z) + 1;
        Location spawnLoc = new Location(world, x + 0.5, y, z + 0.5);
        Biome biome = world.getBiome(spawnLoc);
        String nativeV = nativeVariant(spawnLoc);
        EntityType[] types = {EntityType.PIG, EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.RABBIT};
        List<EntityType> allowed = new ArrayList<>();
        for (EntityType t : types) {
            float apt = biomeCore.loaded("fauna")
                    ? biomeCore.aptitude("fauna", biome, "minecraft:" + t.getKey().getKey(), nativeV)
                    : 1.0f;
            if (apt > 0) allowed.add(t);
        }
        if (allowed.isEmpty()) return;   // biome without native fauna
        if (chunkCount(spawnLoc) >= maxPerChunk) return;
        EntityType type = allowed.get(rng.nextInt(allowed.size()));
        Entity spawned = world.spawnEntity(spawnLoc, type);
        Animal na = newAnimal();
        na.variant = nativeV;
        applyVariant(spawned, nativeV);
        animals.put(spawned.getUniqueId(), na);
        log("{\"ev\":\"spawn\",\"type\":\"" + type + "\",\"variant\":\"" + nativeV + "\"}");
    }

    // ---------- montaria ----------
    private static final java.util.UUID RIDE_UUID = java.util.UUID.fromString("6b1e1a51-0000-4000-8000-000000000001");

    private void rideTick(LivingEntity mount, double speedFactor) {
        if (!(mount instanceof org.bukkit.entity.Horse horse)) return;
        org.bukkit.attribute.AttributeInstance attr = horse.getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED);
        if (attr == null) return;
        double base = 0.225;
        double target = base * speedFactor;
        for (org.bukkit.attribute.AttributeModifier m : attr.getModifiers()) {
            if (m.getUniqueId().equals(RIDE_UUID)) attr.removeModifier(m);
        }
        double delta = target - base;
        if (Math.abs(delta) > 0.001)
            attr.addModifier(new org.bukkit.attribute.AttributeModifier(RIDE_UUID, "eco_ride",
                    delta, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER));
    }

    private int rideLogTick = 0;

    @EventHandler
    public void onPlayerMove(org.bukkit.event.player.PlayerMoveEvent e) {
        org.bukkit.entity.Entity vehicle = e.getPlayer().getVehicle();
        if (!(vehicle instanceof org.bukkit.entity.Horse horse)) return;
        Animal a = animals.computeIfAbsent(horse.getUniqueId(), key -> newAnimal());
        double dx = e.getTo().getX() - e.getFrom().getX();
        double dz = e.getTo().getZ() - e.getFrom().getZ();
        boolean moving = Math.hypot(dx, dz) > 0.02;
        if (moving) {
            if (a.saturation > 0) a.saturation = Math.max(0, a.saturation - 0.005);
            else a.vigor = Math.max(0.2, a.vigor - 0.002);
        }
        double factor = 0.75 + 0.25 * a.saturation + 0.20 * a.vigor;
        rideTick(horse, factor);
        if (++rideLogTick % 20 == 0 || factor < 0.8)
            log("{\"ev\":\"ride\",\"sat\":" + String.format("%.2f", a.saturation)
                    + ",\"vig\":" + String.format("%.2f", a.vigor)
                    + ",\"factor\":" + String.format("%.2f", factor) + "}");
    }

    // ---------- produtos ----------
    @EventHandler
    public void onMilk(PlayerInteractEntityEvent e) {
        if (e.getRightClicked().getType() != EntityType.COW) return;
        if (e.getPlayer().getInventory().getItemInMainHand().getType() != Material.BUCKET) return;
        Animal a = animals.computeIfAbsent(e.getRightClicked().getUniqueId(), key -> newAnimal());
        if (a.vigor < 0.30) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Weak cow: no milk."));
            log("{\"ev\":\"milk_blocked\",\"vig\":" + String.format("%.2f", a.vigor) + "}");
        }
    }

    @EventHandler
    public void onShear(org.bukkit.event.player.PlayerShearEntityEvent e) {
        if (e.getEntity().getType() != EntityType.SHEEP) return;
        Animal a = animals.computeIfAbsent(e.getEntity().getUniqueId(), key -> newAnimal());
        if (a.vigor < 0.30) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Weak sheep: not enough wool."));
            log("{\"ev\":\"shear_blocked\",\"vig\":" + String.format("%.2f", a.vigor) + "}");
            return;
        }
        int extra = (int) Math.floor(a.vigor * 2.0);
        if (extra > 0) {
            e.getEntity().getWorld().dropItemNaturally(e.getEntity().getLocation(),
                    new ItemStack(Material.WHITE_WOOL, extra));
            log("{\"ev\":\"wool_bonus\",\"n\":" + extra + "}");
        }
    }

    // ---------- eventos ----------
    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (!isManaged(e.getEntityType())) return;
        Animal a = animals.remove(e.getEntity().getUniqueId());
        if (a == null) return;
        int farmed = (int) Math.round((12 + rng.nextInt(7)) * a.vigor * a.vigor);
        int meat = Math.max(rng.nextInt(3) + 1, farmed);
        if (e.getEntity().getKiller() instanceof Player k) {
            int loot = k.getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.LOOTING);
            if (loot > 0) meat = (int) Math.round(meat * (1.0 + 0.25 * loot));
        }
        e.getDrops().clear();
        Material drop = switch (e.getEntityType()) {
            case COW -> Material.BEEF;
            case SHEEP -> Material.MUTTON;
            case CHICKEN -> Material.CHICKEN;
            case RABBIT -> Material.RABBIT;
            default -> Material.PORKCHOP;
        };
        e.getDrops().add(new ItemStack(drop, meat));
        log("{\"ev\":\"slaughter\",\"fat\":" + a.vigor + ",\"meat\":" + meat + "}");
    }

    @EventHandler
    public void onBreed(EntityBreedEvent e) {
        if (!requiresFat || !isManaged(e.getEntityType())) return;
        Animal a = animals.computeIfAbsent(e.getMother().getUniqueId(), key -> newAnimal());
        Animal b = animals.computeIfAbsent(e.getFather().getUniqueId(), key -> newAnimal());
        double apt = biomeCore.loaded("fauna")
                ? biomeCore.aptitude("fauna", e.getEntity().getLocation().getWorld().getBiome(e.getEntity().getLocation()),
                    "minecraft:" + e.getEntityType().getKey().getKey(), variantOf((LivingEntity) e.getMother()))
                : 1.0;
        if (Math.min(a.vigor, b.vigor) < minFat) {
            e.setCancelled(true);
            if (e.getBreeder() instanceof Player p) p.sendActionBar(Component.text("Too thin to breed."));
            log("{\"ev\":\"breed_blocked\",\"reason\":\"fat\"}");
            return;
        }
        if (rng.nextDouble() > apt) {
            e.setCancelled(true);
            if (e.getBreeder() instanceof Player p) p.sendActionBar(Component.text("This biome does not favor breeding."));
            log("{\"ev\":\"breed_blocked\",\"reason\":\"bioma\",\"apt\":" + apt + "}");
            return;
        }
        a.vigor = Math.max(0.2, a.vigor - costFat);
        b.vigor = Math.max(0.2, b.vigor - costFat);
        Animal baby = newAnimal();
        baby.variant = nativeVariant(e.getEntity().getLocation());
        animals.put(e.getEntity().getUniqueId(), baby);
        for (Entity parent : new Entity[]{e.getMother(), e.getFather()})
            parent.getWorld().spawnParticle(org.bukkit.Particle.HEART,
                    parent.getLocation().add(0, 1.2, 0), 3, 0.3, 0.3, 0.3, 0);
        log("{\"ev\":\"breed\"}");
    }

    @EventHandler
    public void onFeed(PlayerInteractEntityEvent e) {
        if (!isManaged(e.getRightClicked().getType())) return;
        ItemStack hand = e.getPlayer().getInventory().getItemInMainHand();
        if (hand.getType() != Material.WHEAT) return;
        Animal a = animals.computeIfAbsent(e.getRightClicked().getUniqueId(), key -> newAnimal());
        if (a.satiety >= 0.5) {
            e.getPlayer().sendActionBar(Component.text("Not hungry."));
            return;
        }
        hand.setAmount(hand.getAmount() - 1);
        a.satiety = 1.0;
        log("{\"ev\":\"handfeed\",\"food\":" + 1.0 + "}");
    }

    @EventHandler
    public void onPen(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null || e.getClickedBlock().getType() != Material.COMPOSTER) return;
        String key = locKey(e.getClickedBlock().getLocation());
        if (pens.add(key)) { penLastBreed.putIfAbsent(key, nowDay()); log("{\"ev\":\"pen\",\"at\":\"" + key + "\"}"); }
        if (e.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK
                && e.getItem() != null && e.getItem().getType() == Material.WHEAT
                && e.getClickedBlock().getBlockData() instanceof Levelled before) {
            int lv = before.getLevel();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                Block b2 = e.getClickedBlock();
                if (b2.getBlockData() instanceof Levelled after) {
                    if (after.getLevel() > lv) fillOk++; else fillFail++;
                }
            });
        }
        // level 7 + any compostable = would turn into bone meal and empty the stock
        if (e.getClickedBlock().getBlockData() instanceof Levelled c && c.getLevel() >= 7
                && e.getItem() != null && e.getItem().getType() != Material.AIR) {
            e.setCancelled(true);
            log("{\"ev\":\"bonemeal_blocked\"}");
        }
    }

    @EventHandler
    public void onBreakPen(BlockBreakEvent e) {
        if (e.getBlock().getType() != Material.COMPOSTER) return;
        if (!pens.contains(locKey(e.getBlock().getLocation()))) return;
        if (e.getBlock().getBlockData() instanceof Levelled c && c.getLevel() > 0)
            e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.5, 0.5),
                    new ItemStack(Material.WHEAT, c.getLevel()));
        pens.remove(locKey(e.getBlock().getLocation()));
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        for (Entity ent : e.getChunk().getEntities()) {
            if (ent instanceof LivingEntity le && isManaged(le.getType())
                    && animals.containsKey(le.getUniqueId())) catchupQueue.add(le);
        }
    }

    private void drainCatchup() {
        boolean advanced = false;
        long day = nowDay();
        for (int i = 0; i < catchupPerTick && !catchupQueue.isEmpty(); i++) {
            LivingEntity le = catchupQueue.poll();
            if (le == null || !le.isValid()) continue;
            Animal a = animals.get(le.getUniqueId());
            if (a == null) continue;
            a.px = le.getLocation().getX(); a.pz = le.getLocation().getZ();
            long days = day - a.lastDay;
            if (days <= 0) continue;
            if (days > maxCatchDays) days = maxCatchDays;
            a.hasWater = checkWater(le);
            if (a.pen == null) a.pen = nearestPen(le);
            if (a.pen != null) le.setPersistent(true);
            for (long d = 0; d < days; d++) advanceDay(a);
            a.lastDay = day;
            log("{\"ev\":\"catchup_queue\",\"days\":" + days + ",\"fat\":" + a.vigor + "}");
            advanced = true;
        }
        if (advanced && catchupQueue.isEmpty()) saveState();
    }

    // ---------- persistence ----------
    private File stateFile() { return new File(plugin.getDataFolder(), "state.yml"); }

    private void loadState() {
        File f = stateFile();
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        simBaseDay = y.getLong("day", 0);
        long day = simBaseDay;
        for (String id : y.getKeys(false)) {
            if (id.equals("day") || id.equals("pens")) continue;
            String base = id;
            Animal a = new Animal();
            a.satiety = y.getDouble(base + ".food", 0.6);
            a.hydration = y.getDouble(base + ".water", 0.6);
            a.vigor = y.getDouble(base + ".vigor", y.getDouble(base + ".fat", 0.2));
            a.lastDay = y.getLong(base + ".lastDay", day);
            a.hasWater = y.getBoolean(base + ".hasWater", false);
            a.pen = y.getString(base + ".pen", null);
            a.region = y.getLong(base + ".region", Long.MIN_VALUE);
            animals.put(UUID.fromString(base), a);
        }
        pens.addAll(y.getStringList("pens"));
    }

    private void saveState() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("day", nowDay());
        for (Map.Entry<UUID, Animal> en : animals.entrySet()) {
            String b = en.getKey().toString();
            Animal a = en.getValue();
            y.set(b + ".food", a.satiety);
            y.set(b + ".water", a.hydration);
            y.set(b + ".vigor", a.vigor);
            y.set(b + ".lastDay", a.lastDay);
            y.set(b + ".hasWater", a.hasWater);
            y.set(b + ".pen", a.pen);
            y.set(b + ".region", a.region);
        }
        y.set("pens", new ArrayList<>(pens));
        try { y.save(stateFile()); } catch (Exception ignored) {}
    }

    // ---------- comandos ----------
    public boolean handleCommand(CommandSender s, String[] a) {
        if (a.length == 0) { s.sendMessage("uso: /fauna status|trough x y z|age <dias>|catchup|save|vigor <v>"); return true; }
        switch (a[0]) {
            case "trough" -> {
                if (a.length < 4) { s.sendMessage("uso: /fauna trough x y z"); return true; }
                Location loc = new Location(world, Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
                if (loc.getBlock().getType() != Material.COMPOSTER) { s.sendMessage("not a composter"); return true; }
                pens.add(locKey(loc));
                penLastBreed.putIfAbsent(locKey(loc), nowDay());
                s.sendMessage("comedouro registrado: " + locKey(loc));
            }
            case "age" -> {
                long d = a.length > 1 ? Long.parseLong(a[1]) : 3;
                for (Animal an : animals.values()) an.lastDay = nowDay() - d;
                s.sendMessage("idade ajustada em " + d + " dias");
            }
            case "catchup" -> {
                long day = nowDay();
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!isManaged(e.getType())) continue;
                    Animal an = animals.get(e.getUniqueId());
                    if (an == null) continue;
                    long days = Math.min(maxCatchDays, day - an.lastDay);
                    an.hasWater = checkWater(e);
                    if (an.pen == null) an.pen = nearestPen(e);
                    for (long i = 0; i < days; i++) advanceDay(an);
                    an.lastDay = day;
                    log("{\"ev\":\"catchup\",\"days\":" + days + ",\"fat\":" + an.vigor + "}");
                }
                saveState();
                s.sendMessage("catch-up aplicado");
            }
            case "save" -> { saveState(); s.sendMessage("salvo"); }
            case "variant" -> {
                String v = a[1].toLowerCase();
                int n = 0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities())
                    if (isManaged(e.getType())) {
                        Animal an = animals.computeIfAbsent(e.getUniqueId(), key -> newAnimal());
                        an.variant = v;
                        applyVariant(e, v);
                        n++;
                    }
                s.sendMessage("variant=" + v + " on " + n + " animals");
            }
            case "list" -> {
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!isManaged(e.getType())) continue;
                    Animal an = animals.get(e.getUniqueId());
                    String info = an == null ? "no state"
                            : String.format("vigor=%.2f sat=%.2f hyd=%.2f satur=%.2f pen=%s hw=%s var=%s lastDay=%d",
                            an.vigor, an.satiety, an.hydration, an.saturation, an.pen != null, an.hasWater,
                            variantOf(e), an.lastDay);
                    s.sendMessage("an " + e.getLocation().getBlockX() + "," + e.getLocation().getBlockZ() + " " + info);
                }
            }
            case "fastforward" -> {
                long d = Math.max(1, Long.parseLong(a[1]));
                simOffset += d * 20L * daySeconds;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!isManaged(e.getType())) continue;
                    Animal an = animals.computeIfAbsent(e.getUniqueId(), key -> newAnimal());
                    if (an.pen == null) an.pen = nearestPen(e);
                    if (an.pen != null) e.setPersistent(true);
                    an.region = regionKey(e.getLocation());
                    an.px = e.getLocation().getX(); an.pz = e.getLocation().getZ();
                    an.vApt = biomeCore.loaded("fauna")
                            ? biomeCore.aptitude("fauna", e.getWorld().getBiome(e.getLocation()),
                                "minecraft:" + e.getType().getKey().getKey(), an.variant)
                            : 1.0;
                    long days = Math.min(maxCatchDays, nowDay() - an.lastDay);
                    if (days <= 0) continue;
                    an.hasWater = checkWater(e);
                    for (long i = 0; i < days; i++) advanceDay(an);
                    an.lastDay = nowDay();
                }
                penBreedingSince();
                saveState();
                s.sendMessage("fastforward " + d + " days (day=" + nowDay() + ")");
            }
            case "unloadchunk" -> {
                boolean ok = world.unloadChunk(Integer.parseInt(a[1]) >> 4, Integer.parseInt(a[2]) >> 4);
                s.sendMessage("unload=" + ok + " chunk=" + (Integer.parseInt(a[1]) >> 4) + "," + (Integer.parseInt(a[2]) >> 4));
            }
            case "loadchunk" -> {
                world.loadChunk(Integer.parseInt(a[1]) >> 4, Integer.parseInt(a[2]) >> 4, true);
                s.sendMessage("load ok chunk=" + (Integer.parseInt(a[1]) >> 4) + "," + (Integer.parseInt(a[2]) >> 4));
            }
            case "counttest" -> {
                long key = regionKey(refLocation());
                int before = countIn(key);
                UUID fake = UUID.randomUUID();
                Animal fakeAnimal = new Animal();
                fakeAnimal.pen = "world:0:-61:0";
                fakeAnimal.region = key;
                animals.put(fake, fakeAnimal);
                int after = countIn(key);
                animals.remove(fake);
                s.sendMessage("counttest: antes=" + before + " depois=" + after + " (esperado +1)");
            }
            case "count" -> {
                long key = regionKey(refLocation());
                Set<UUID> loaded = new HashSet<>();
                int n = 0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!isManaged(e.getType())) continue;
                    loaded.add(e.getUniqueId());
                    if (w.equals(world) && regionKey(e.getLocation()) == key) n++;
                }
                int persisted = 0;
                for (Map.Entry<UUID, Animal> en : animals.entrySet())
                    if (en.getValue().pen != null && en.getValue().region == key && !loaded.contains(en.getKey())) persisted++;
                s.sendMessage("regiao=" + key + " total=" + (n + persisted) + " carregados=" + n + " persistidos=" + persisted);
            }
            case "tickbench" -> {
                int n = a.length > 1 ? Integer.parseInt(a[1]) : 100;
                long t0 = System.nanoTime();
                for (int i = 0; i < n; i++) tick();
                long dt = System.nanoTime() - t0;
                s.sendMessage(String.format("tickbench %d: %.3f ms/tick", n, dt / 1e6 / n));
                pluginLog(String.format("tickbench %d: %.3f ms/tick", n, dt / 1e6 / n));
            }
            case "pause" -> { ticking = !ticking; s.sendMessage("tick=" + ticking); }
            case "fat", "vigor" -> {
                double v = a.length > 1 ? Double.parseDouble(a[1]) : 1.0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities())
                    if (isManaged(e.getType())) animals.computeIfAbsent(e.getUniqueId(), key -> newAnimal()).vigor = v;
                s.sendMessage("vigor=" + v);
            }
            case "saturation" -> {
                double v = a.length > 1 ? Double.parseDouble(a[1]) : 1.0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities())
                    if (isManaged(e.getType())) animals.computeIfAbsent(e.getUniqueId(), key -> newAnimal()).saturation = v;
                s.sendMessage("saturation=" + v);
            }
            default -> {
                int n = 0; double fat = 0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities())
                    if (isManaged(e.getType())) { n++; fat += animals.computeIfAbsent(e.getUniqueId(), key -> newAnimal()).vigor; }
                int stock = 0;
                for (String pk : pens) {
                    Location penLoc = str2loc(pk);
                    if (penLoc == null || penLoc.getBlock().getType() != Material.COMPOSTER) continue;
                    if (penLoc.getBlock().getBlockData() instanceof Levelled lev) stock += lev.getLevel();
                }
                s.sendMessage("lenha fillOk=" + fillOk + " fillFail=" + fillFail + " meals=" + mealsTotal + " skip=" + eatSkip + " semEstoque=" + eatNoStock);
                s.sendMessage("animals=" + n + " avgVigor=" + (n == 0 ? 0 : fat / n)
                        + " pens=" + pens.size() + " levels=" + stock + " day=" + nowDay());
            }
        }
        return true;
    }

    private void pluginLog(String msg) { plugin.getLogger().info(msg); }

    private void applyVariant(Entity e, String key) {
        Key k = Key.key("minecraft", key);
        if (e instanceof Pig p) p.setVariant(p.getVariant().getKey().equals(k) ? p.getVariant() : variantRef(Pig.Variant.class, k));
    }

    private <T extends Keyed> T variantRef(Class<T> type, Key key) {
        Registry<T> reg = Bukkit.getRegistry(type);
        T v = reg == null ? null : reg.get(key);
        return v;
    }

    private void log(String json) {
        try (java.io.FileWriter fw = new java.io.FileWriter(new File(plugin.getDataFolder(), "events.log"), true)) {
            fw.write(json + "\n");
        } catch (Exception ignored) {}
    }

    private static String locKey(Location l) {
        return l.getWorld().getName() + ":" + l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ();
    }

    private static Location str2loc(String s) {
        String[] p = s.split(":");
        World w = Bukkit.getWorld(p[0]);
        if (w == null) return null;
        return new Location(w, Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
    }
}
