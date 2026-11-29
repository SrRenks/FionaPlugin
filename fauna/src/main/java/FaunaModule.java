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
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getPluginManager().registerEvents(breeding, plugin);
        plugin.getServer().getPluginManager().registerEvents(spawning, plugin);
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
        FaunaAnimal a = animals.computeIfAbsent(horse.getUniqueId(), key -> vitality.newAnimal());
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
        FaunaAnimal a = animals.computeIfAbsent(e.getRightClicked().getUniqueId(), key -> vitality.newAnimal());
        if (a.vigor < 0.30) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Weak cow: no milk."));
            log("{\"ev\":\"milk_blocked\",\"vig\":" + String.format("%.2f", a.vigor) + "}");
        }
    }

    @EventHandler
    public void onShear(org.bukkit.event.player.PlayerShearEntityEvent e) {
        if (e.getEntity().getType() != EntityType.SHEEP) return;
        FaunaAnimal a = animals.computeIfAbsent(e.getEntity().getUniqueId(), key -> vitality.newAnimal());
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
        if (!FaunaTypes.isManaged(e.getEntityType())) return;
        FaunaAnimal a = animals.remove(e.getEntity().getUniqueId());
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
    public void onFeed(PlayerInteractEntityEvent e) {
        if (!FaunaTypes.isManaged(e.getRightClicked().getType())) return;
        ItemStack hand = e.getPlayer().getInventory().getItemInMainHand();
        if (hand.getType() != Material.WHEAT) return;
        FaunaAnimal a = animals.computeIfAbsent(e.getRightClicked().getUniqueId(), key -> vitality.newAnimal());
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
        String key = FaunaPositions.locKey(e.getClickedBlock().getLocation());
        if (pens.add(key)) { penLastBreed.putIfAbsent(key, nowDay()); log("{\"ev\":\"pen\",\"at\":\"" + key + "\"}"); }
        if (e.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK
                && e.getItem() != null && e.getItem().getType() == Material.WHEAT
                && e.getClickedBlock().getBlockData() instanceof Levelled before) {
            int lv = before.getLevel();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                Block b2 = e.getClickedBlock();
                if (b2.getBlockData() instanceof Levelled after) {
                    if (after.getLevel() > lv) counters.fillOk++; else counters.fillFail++;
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
        if (!pens.contains(FaunaPositions.locKey(e.getBlock().getLocation()))) return;
        if (e.getBlock().getBlockData() instanceof Levelled c && c.getLevel() > 0)
            e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.5, 0.5),
                    new ItemStack(Material.WHEAT, c.getLevel()));
        pens.remove(FaunaPositions.locKey(e.getBlock().getLocation()));
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        vitality.onChunkLoad(e);
    }

    // ---------- comandos ----------
    public boolean handleCommand(CommandSender s, String[] a) {
        if (a.length == 0) { s.sendMessage("uso: /fauna status|trough x y z|age <dias>|catchup|save|vigor <v>"); return true; }
        switch (a[0]) {
            case "trough" -> {
                if (a.length < 4) { s.sendMessage("uso: /fauna trough x y z"); return true; }
                Location loc = new Location(world, Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
                if (loc.getBlock().getType() != Material.COMPOSTER) { s.sendMessage("not a composter"); return true; }
                pens.add(FaunaPositions.locKey(loc));
                penLastBreed.putIfAbsent(FaunaPositions.locKey(loc), nowDay());
                s.sendMessage("comedouro registrado: " + FaunaPositions.locKey(loc));
            }
            case "age" -> {
                long d = a.length > 1 ? Long.parseLong(a[1]) : 3;
                for (FaunaAnimal an : animals.values()) an.lastDay = nowDay() - d;
                s.sendMessage("idade ajustada em " + d + " dias");
            }
            case "catchup" -> {
                long day = nowDay();
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!FaunaTypes.isManaged(e.getType())) continue;
                    FaunaAnimal an = animals.get(e.getUniqueId());
                    if (an == null) continue;
                    long days = Math.min(settings.maxCatchDays, day - an.lastDay);
                    an.hasWater = vitality.checkWater(e);
                    if (an.pen == null) an.pen = vitality.nearestPen(e);
                    for (long i = 0; i < days; i++) vitality.advanceDay(an);
                    an.lastDay = day;
                    log("{\"ev\":\"catchup\",\"days\":" + days + ",\"fat\":" + an.vigor + "}");
                }
                persistence.save();
                s.sendMessage("catch-up aplicado");
            }
            case "save" -> { persistence.save(); s.sendMessage("salvo"); }
            case "variant" -> {
                String v = a[1].toLowerCase();
                int n = 0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities())
                    if (FaunaTypes.isManaged(e.getType())) {
                        FaunaAnimal an = animals.computeIfAbsent(e.getUniqueId(), key -> vitality.newAnimal());
                        an.variant = v;
                        FaunaVariants.applyVariant(e, v);
                        n++;
                    }
                s.sendMessage("variant=" + v + " on " + n + " animals");
            }
            case "list" -> {
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!FaunaTypes.isManaged(e.getType())) continue;
                    FaunaAnimal an = animals.get(e.getUniqueId());
                    String info = an == null ? "no state"
                            : String.format("vigor=%.2f sat=%.2f hyd=%.2f satur=%.2f pen=%s hw=%s var=%s lastDay=%d",
                            an.vigor, an.satiety, an.hydration, an.saturation, an.pen != null, an.hasWater,
                            FaunaVariants.variantOf(e), an.lastDay);
                    s.sendMessage("an " + e.getLocation().getBlockX() + "," + e.getLocation().getBlockZ() + " " + info);
                }
            }
            case "fastforward" -> {
                long d = Math.max(1, Long.parseLong(a[1]));
                clock.addOffset(d * 20L * settings.daySeconds);
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!FaunaTypes.isManaged(e.getType())) continue;
                    FaunaAnimal an = animals.computeIfAbsent(e.getUniqueId(), key -> vitality.newAnimal());
                    if (an.pen == null) an.pen = vitality.nearestPen(e);
                    if (an.pen != null) e.setPersistent(true);
                    an.region = FaunaPositions.regionKey(e.getLocation());
                    an.px = e.getLocation().getX(); an.pz = e.getLocation().getZ();
                    an.vApt = biomeCore.loaded("fauna")
                            ? biomeCore.aptitude("fauna", e.getWorld().getBiome(e.getLocation()),
                                "minecraft:" + e.getType().getKey().getKey(), an.variant)
                            : 1.0;
                    long days = Math.min(settings.maxCatchDays, nowDay() - an.lastDay);
                    if (days <= 0) continue;
                    an.hasWater = vitality.checkWater(e);
                    for (long i = 0; i < days; i++) vitality.advanceDay(an);
                    an.lastDay = nowDay();
                }
                breeding.penBreedingSince();
                persistence.save();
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
                long key = FaunaPositions.regionKey(vitality.refLocation());
                int before = spawning.countIn(key);
                UUID fake = UUID.randomUUID();
                FaunaAnimal fakeFaunaAnimal = new FaunaAnimal();
                fakeFaunaAnimal.pen = "world:0:-61:0";
                fakeFaunaAnimal.region = key;
                animals.put(fake, fakeFaunaAnimal);
                int after = spawning.countIn(key);
                animals.remove(fake);
                s.sendMessage("counttest: antes=" + before + " depois=" + after + " (esperado +1)");
            }
            case "count" -> {
                long key = FaunaPositions.regionKey(vitality.refLocation());
                Set<UUID> loaded = new HashSet<>();
                int n = 0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!FaunaTypes.isManaged(e.getType())) continue;
                    loaded.add(e.getUniqueId());
                    if (w.equals(world) && FaunaPositions.regionKey(e.getLocation()) == key) n++;
                }
                int persisted = 0;
                for (Map.Entry<UUID, FaunaAnimal> en : animals.entrySet())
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
                    if (FaunaTypes.isManaged(e.getType())) animals.computeIfAbsent(e.getUniqueId(), key -> vitality.newAnimal()).vigor = v;
                s.sendMessage("vigor=" + v);
            }
            case "saturation" -> {
                double v = a.length > 1 ? Double.parseDouble(a[1]) : 1.0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities())
                    if (FaunaTypes.isManaged(e.getType())) animals.computeIfAbsent(e.getUniqueId(), key -> vitality.newAnimal()).saturation = v;
                s.sendMessage("saturation=" + v);
            }
            default -> {
                int n = 0; double fat = 0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities())
                    if (FaunaTypes.isManaged(e.getType())) { n++; fat += animals.computeIfAbsent(e.getUniqueId(), key -> vitality.newAnimal()).vigor; }
                int stock = 0;
                for (String pk : pens) {
                    Location penLoc = FaunaPositions.str2loc(pk);
                    if (penLoc == null || penLoc.getBlock().getType() != Material.COMPOSTER) continue;
                    if (penLoc.getBlock().getBlockData() instanceof Levelled lev) stock += lev.getLevel();
                }
                s.sendMessage("lenha fillOk=" + counters.fillOk + " fillFail=" + counters.fillFail + " meals=" + counters.meals + " skip=" + counters.eatSkip + " semEstoque=" + counters.eatNoStock);
                s.sendMessage("animals=" + n + " avgVigor=" + (n == 0 ? 0 : fat / n)
                        + " pens=" + pens.size() + " levels=" + stock + " day=" + nowDay());
            }
        }
        return true;
    }

    private void pluginLog(String msg) { plugin.getLogger().info(msg); }

    private void log(String json) {
        try (java.io.FileWriter fw = new java.io.FileWriter(new File(plugin.getDataFolder(), "events.log"), true)) {
            fw.write(json + "\n");
        } catch (Exception ignored) {}
    }
}
