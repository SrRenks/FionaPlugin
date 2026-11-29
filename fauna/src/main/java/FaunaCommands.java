import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.Levelled;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Parses the /fauna admin and status commands. */
final class FaunaCommands {
    record Wiring(JavaPlugin plugin, BiomeService biomeCore, FaunaSettings settings, FaunaHerd herd,
                  FaunaClock clock, FaunaCounters counters, FaunaVitality vitality, FaunaBreeding breeding,
                  FaunaSpawning spawning, FaunaPersistence persistence,
                  BooleanSupplier toggleTicking, Runnable tickRunnable, Consumer<String> log) {
    }

    private final JavaPlugin plugin;
    private final BiomeService biomeCore;
    private final FaunaSettings settings;
    private final Map<UUID, FaunaAnimal> animals;
    private final Set<String> pens;
    private final Map<String, Long> penLastBreed;
    private final FaunaClock clock;
    private final FaunaCounters counters;
    private final FaunaVitality vitality;
    private final FaunaBreeding breeding;
    private final FaunaSpawning spawning;
    private final FaunaPersistence persistence;
    private final BooleanSupplier toggleTicking;
    private final Runnable tickRunnable;
    private final Consumer<String> log;

    FaunaCommands(Wiring wiring) {
        this.plugin = wiring.plugin();
        this.biomeCore = wiring.biomeCore();
        this.settings = wiring.settings();
        this.animals = wiring.herd().animals;
        this.pens = wiring.herd().pens;
        this.penLastBreed = wiring.herd().penLastBreed;
        this.clock = wiring.clock();
        this.counters = wiring.counters();
        this.vitality = wiring.vitality();
        this.breeding = wiring.breeding();
        this.spawning = wiring.spawning();
        this.persistence = wiring.persistence();
        this.toggleTicking = wiring.toggleTicking();
        this.tickRunnable = wiring.tickRunnable();
        this.log = wiring.log();
    }

    private static World world(CommandSender sender) {
        return sender instanceof org.bukkit.entity.Player p ? p.getWorld()
                : sender.getServer().getWorlds().get(0);
    }

    private long nowDay() {
        return clock.nowDay();
    }

    private void pluginLog(String msg) {
        plugin.getLogger().info(msg);
    }

    public boolean handleCommand(CommandSender s, String[] a) {
        if (a.length == 0) { s.sendMessage("uso: /fauna status|trough x y z|age <dias>|catchup|save|vigor <v>"); return true; }
        switch (a[0]) {
            case "trough" -> {
                if (a.length < 4) { s.sendMessage("uso: /fauna trough x y z"); return true; }
                Location loc = new Location(world(s), Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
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
                    an.world = w.getName();
                    an.bx = e.getLocation().getBlockX();
                    an.by = e.getLocation().getBlockY();
                    an.bz = e.getLocation().getBlockZ();
                    long days = Math.min(settings.maxCatchDays, day - an.lastDay);
                    an.hasWater = vitality.checkWater(e);
                    if (an.pen == null) an.pen = vitality.nearestPen(e);
                    for (long i = 0; i < days; i++) vitality.advanceDay(an);
                    an.lastDay = day;
                    log.accept("{\"ev\":\"catchup\",\"days\":" + days + ",\"fat\":" + an.vigor + "}");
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
                    an.world = w.getName();
                    an.bx = e.getLocation().getBlockX();
                    an.by = e.getLocation().getBlockY();
                    an.bz = e.getLocation().getBlockZ();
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
                boolean ok = world(s).unloadChunk(Integer.parseInt(a[1]) >> 4, Integer.parseInt(a[2]) >> 4);
                s.sendMessage("unload=" + ok + " chunk=" + (Integer.parseInt(a[1]) >> 4) + "," + (Integer.parseInt(a[2]) >> 4));
            }
            case "loadchunk" -> {
                world(s).loadChunk(Integer.parseInt(a[1]) >> 4, Integer.parseInt(a[2]) >> 4, true);
                s.sendMessage("load ok chunk=" + (Integer.parseInt(a[1]) >> 4) + "," + (Integer.parseInt(a[2]) >> 4));
            }
            case "counttest" -> {
                long key = FaunaPositions.regionKey(vitality.refLocation(world(s)));
                int before = spawning.countIn(world(s), key);
                UUID fake = UUID.randomUUID();
                FaunaAnimal fakeFaunaAnimal = new FaunaAnimal();
                fakeFaunaAnimal.pen = world(s).getName() + ":0:-61:0";
                fakeFaunaAnimal.region = key;
                animals.put(fake, fakeFaunaAnimal);
                int after = spawning.countIn(world(s), key);
                animals.remove(fake);
                s.sendMessage("counttest: antes=" + before + " depois=" + after + " (esperado +1)");
            }
            case "count" -> {
                long key = FaunaPositions.regionKey(vitality.refLocation(world(s)));
                Set<UUID> loaded = new HashSet<>();
                int n = 0;
                for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) {
                    if (!FaunaTypes.isManaged(e.getType())) continue;
                    loaded.add(e.getUniqueId());
                    if (w.equals(world(s)) && FaunaPositions.regionKey(e.getLocation()) == key) n++;
                }
                int persisted = 0;
                for (Map.Entry<UUID, FaunaAnimal> en : animals.entrySet())
                    if (en.getValue().pen != null && en.getValue().region == key && !loaded.contains(en.getKey())) persisted++;
                s.sendMessage("regiao=" + key + " total=" + (n + persisted) + " carregados=" + n + " persistidos=" + persisted);
            }
            case "tickbench" -> {
                int n = a.length > 1 ? Integer.parseInt(a[1]) : 100;
                long t0 = System.nanoTime();
                for (int i = 0; i < n; i++) tickRunnable.run();
                long dt = System.nanoTime() - t0;
                s.sendMessage(String.format("tickbench %d: %.3f ms/tick", n, dt / 1e6 / n));
                pluginLog(String.format("tickbench %d: %.3f ms/tick", n, dt / 1e6 / n));
            }
            case "pause" -> { boolean on = toggleTicking.getAsBoolean(); s.sendMessage("tick=" + on); }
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
                s.sendMessage("lenha fillOk=" + counters.fillOk + " fillFail=" + counters.fillFail + " meals=" + counters.meals + " graze=" + counters.grazes + " skip=" + counters.eatSkip + " semEstoque=" + counters.eatNoStock);
                s.sendMessage("animals=" + n + " avgVigor=" + (n == 0 ? 0 : fat / n)
                        + " pens=" + pens.size() + " levels=" + stock + " day=" + nowDay());
            }
        }
        return true;
    }

}
