import net.kyori.adventure.text.Component;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Entity breeding and the pen reproduction roll. */
final class FaunaBreeding implements Listener {
    record Wiring(BiomeService core, FaunaSettings settings, FaunaHerd herd, FaunaVitality vitality,
                  FaunaClock clock, Random rng, Consumer<String> log) {
    }

    private final BiomeService core;
    private final FaunaSettings settings;
    private final FaunaHerd herd;
    private final FaunaVitality vitality;
    private final FaunaClock clock;
    private final Random rng;
    private final Consumer<String> log;
    private final FaunaLimits limits;
    private final FaunaForage forage;

    FaunaBreeding(Wiring wiring) {
        this.core = wiring.core();
        this.settings = wiring.settings();
        this.herd = wiring.herd();
        this.vitality = wiring.vitality();
        this.clock = wiring.clock();
        this.rng = wiring.rng();
        this.log = wiring.log();
        this.limits = new FaunaLimits(settings.maxPerPairPerDay, settings.maxPerChunkPerDay);
        this.forage = new FaunaForage(clock);
    }

    void penBreedingSince() {
        for (String pen : herd.pens) {
            long last = herd.penLastBreed.getOrDefault(pen, clock.nowDay());
            long days = Math.min(30, clock.nowDay() - last);
            if (days <= 0) continue;
            herd.penLastBreed.put(pen, clock.nowDay());
            penBreeding(pen, (int) days);
        }
    }

    private void penBreeding(String penOnly, int days) {
        long firstDay = clock.nowDay() - days + 1;
        for (int d = 0; d < days; d++) {
            limits.prune(firstDay + d);
            for (String pen : herd.pens) {
                if (penOnly != null && !pen.equals(penOnly)) continue;
                var penLoc = FaunaPositions.str2loc(pen);
                if (penLoc == null) continue;
                List<UUID> fat = new ArrayList<>();
                int herdCount = 0;
                for (Entity ent : penLoc.getWorld().getNearbyEntities(penLoc, 16, 8, 16)) {
                    if (ent instanceof LivingEntity le && FaunaTypes.isManaged(le.getType())) herdCount++;
                }
                Set<UUID> loadedIds = new HashSet<>();
                for (Entity ent : penLoc.getWorld().getNearbyEntities(penLoc, 16, 8, 16))
                    if (ent instanceof LivingEntity le) loadedIds.add(le.getUniqueId());
                for (var en : herd.animals.entrySet()) {
                    if (pen.equals(en.getValue().pen) && !loadedIds.contains(en.getKey())) herdCount++;
                }
                for (var en : herd.animals.entrySet()) {
                    if (!pen.equals(en.getValue().pen)) continue;
                    if (en.getValue().vigor >= 0.6) fat.add(en.getKey());
                }
                if (herdCount >= settings.penMax) continue;
                int pairs = fat.size() / 2;
                if (pairs <= 0) continue;
                double vApt = 1.0;
                if (core.loaded("fauna")) {
                    var penBiome = penLoc.getWorld().getBiome(penLoc);
                    String bestVariant = FaunaVariants.nativeVariant(penLoc);
                    vApt = core.aptitude("fauna", penBiome, "minecraft:pig", bestVariant);
                }
                vApt *= FaunaForage.breedingMultiplier(forage.foodAt(penLoc.getWorld(),
                        penLoc.getBlockX(), penLoc.getBlockY(), penLoc.getBlockZ()));
                vApt *= FionaServices.seasons().breedingFactor(penLoc.getWorld());
                if (rng.nextDouble() >= pairs * settings.penBreedChance * vApt) continue;
                fat.sort((x, y) -> Double.compare(herd.animals.get(y).vigor, herd.animals.get(x).vigor));
                UUID id1 = fat.get(0), id2 = fat.get(1);
                if (!limits.allowPair(id1, id2)) continue;
                if (!limits.allowChunk(penLoc.getWorld().getName(), penLoc.getBlockX(), penLoc.getBlockZ())) continue;
                limits.recordPair(id1, id2);
                limits.recordChunk(penLoc.getWorld().getName(), penLoc.getBlockX(), penLoc.getBlockZ());
                FaunaAnimal p1 = herd.animals.get(id1), p2 = herd.animals.get(id2);
                p1.vigor = Math.max(0.2, p1.vigor - 0.3);
                p2.vigor = Math.max(0.2, p2.vigor - 0.3);
                Entity baby = penLoc.getWorld().spawnEntity(penLoc.clone().add(rng.nextDouble() * 2 - 1, 1, rng.nextDouble() * 2 - 1), org.bukkit.entity.EntityType.PIG);
                FaunaAnimal na = vitality.newAnimal();
                na.world = baby.getWorld().getName();
                na.bx = baby.getLocation().getBlockX();
                na.by = baby.getLocation().getBlockY();
                na.bz = baby.getLocation().getBlockZ();
                herd.animals.put(baby.getUniqueId(), na);
                na.pen = pen;
                na.region = FaunaPositions.regionKey(baby.getLocation());
                log.accept("{\"ev\":\"pen_breed\",\"pen\":\"" + pen + "\",\"herd\":" + herdCount + "}");
            }
        }
    }

    @EventHandler
    public void onBreed(EntityBreedEvent e) {
        if (!settings.requiresFat || !FaunaTypes.isManaged(e.getEntityType())) return;
        FaunaAnimal a = herd.animals.computeIfAbsent(e.getMother().getUniqueId(), key -> vitality.newAnimal());
        FaunaAnimal b = herd.animals.computeIfAbsent(e.getFather().getUniqueId(), key -> vitality.newAnimal());
        a.world = e.getMother().getWorld().getName();
        a.bx = e.getMother().getLocation().getBlockX();
        a.by = e.getMother().getLocation().getBlockY();
        a.bz = e.getMother().getLocation().getBlockZ();
        b.world = e.getFather().getWorld().getName();
        b.bx = e.getFather().getLocation().getBlockX();
        b.by = e.getFather().getLocation().getBlockY();
        b.bz = e.getFather().getLocation().getBlockZ();
        double apt = core.loaded("fauna")
                ? core.aptitude("fauna", e.getEntity().getLocation().getWorld().getBiome(e.getEntity().getLocation()),
                    "minecraft:" + e.getEntityType().getKey().getKey(), FaunaVariants.variantOf((LivingEntity) e.getMother()))
                : 1.0;
        apt *= FaunaForage.breedingMultiplier(forage.food(a));
        apt *= FionaServices.seasons().breedingFactor(e.getEntity().getWorld());
        if (Math.min(a.vigor, b.vigor) < settings.minFat) {
            e.setCancelled(true);
            if (e.getBreeder() instanceof Player p) p.sendActionBar(Component.text("Too thin to breed."));
            log.accept("{\"ev\":\"breed_blocked\",\"reason\":\"fat\"}");
            return;
        }
        if (rng.nextDouble() > apt) {
            e.setCancelled(true);
            if (e.getBreeder() instanceof Player p) p.sendActionBar(Component.text("This biome does not favor breeding."));
            log.accept("{\"ev\":\"breed_blocked\",\"reason\":\"bioma\",\"apt\":" + apt + "}");
            return;
        }
        limits.prune(clock.nowDay());
        UUID mother = e.getMother().getUniqueId(), father = e.getFather().getUniqueId();
        if (!limits.allowPair(mother, father)) {
            e.setCancelled(true);
            if (e.getBreeder() instanceof Player p) p.sendActionBar(Component.text("Pair breeding cap reached."));
            log.accept("{\"ev\":\"breed_blocked\",\"reason\":\"pair-cap\"}");
            return;
        }
        if (!limits.allowChunk(e.getEntity().getWorld().getName(),
                e.getEntity().getLocation().getBlockX(), e.getEntity().getLocation().getBlockZ())) {
            e.setCancelled(true);
            if (e.getBreeder() instanceof Player p) p.sendActionBar(Component.text("Chunk breeding cap reached."));
            log.accept("{\"ev\":\"breed_blocked\",\"reason\":\"chunk-cap\"}");
            return;
        }
        limits.recordPair(mother, father);
        limits.recordChunk(e.getEntity().getWorld().getName(),
                e.getEntity().getLocation().getBlockX(), e.getEntity().getLocation().getBlockZ());
        a.vigor = Math.max(0.2, a.vigor - settings.costFat);
        b.vigor = Math.max(0.2, b.vigor - settings.costFat);
        FaunaAnimal baby = vitality.newAnimal();
        baby.world = e.getEntity().getWorld().getName();
        baby.bx = e.getEntity().getLocation().getBlockX();
        baby.by = e.getEntity().getLocation().getBlockY();
        baby.bz = e.getEntity().getLocation().getBlockZ();
        baby.variant = FaunaVariants.nativeVariant(e.getEntity().getLocation());
        herd.animals.put(e.getEntity().getUniqueId(), baby);
        for (Entity parent : new Entity[]{e.getMother(), e.getFather()})
            parent.getWorld().spawnParticle(Particle.HEART,
                    parent.getLocation().add(0, 1.2, 0), 3, 0.3, 0.3, 0.3, 0);
        log.accept("{\"ev\":\"breed\"}");
    }
}
