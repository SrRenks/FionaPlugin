import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Natural-spawn mask and the region seeding/respawn pass. */
final class FaunaSpawning implements Listener {
    record Wiring(BiomeService core, FaunaSettings settings, FaunaHerd herd, FaunaVitality vitality,
                  Random rng, Consumer<String> log) {
    }

    private final BiomeService core;
    private final FaunaSettings settings;
    private final FaunaHerd herd;
    private final FaunaVitality vitality;
    private final Random rng;
    private final Consumer<String> log;
    private final Map<String, Long> lastSpawn = new HashMap<>();

    FaunaSpawning(Wiring wiring) {
        this.core = wiring.core();
        this.settings = wiring.settings();
        this.herd = wiring.herd();
        this.vitality = wiring.vitality();
        this.rng = wiring.rng();
        this.log = wiring.log();
    }

    @EventHandler(ignoreCancelled = true)
    public void onNaturalSpawn(CreatureSpawnEvent e) {
        if (!FaunaTypes.isManaged(e.getEntityType())) return;
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL
                && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CHUNK_GEN) return;
        e.setCancelled(true);
    }

    void manageSpawn() {
        World first = Bukkit.getWorlds().get(0);
        for (World world : Bukkit.getWorlds()) {
            if (!world.equals(first) && world.getPlayers().isEmpty()) continue;
            manageSpawn(world);
        }
    }

    private void manageSpawn(World world) {
        if (settings.maxPerWorld > 0 && countWorld(world) >= settings.maxPerWorld) return;
        long key = FaunaPositions.regionKey(vitality.refLocation(world));
        String seededKey = world.getName() + ":" + key;
        if (!herd.seeded.contains(seededKey)) {
            herd.seeded.add(seededKey);
            for (int i = 0; i < settings.k; i++) spawnIn(world, key);
            lastSpawn.put(seededKey, System.currentTimeMillis());
            log.accept("{\"ev\":\"seed\",\"world\":\"" + world.getName() + "\",\"region\":" + key + ",\"k\":" + settings.k + "}");
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastSpawn.getOrDefault(seededKey, 0L) < settings.respawnMs) return;
        if (countIn(world, key) >= settings.k) return;
        spawnIn(world, key);
        lastSpawn.put(seededKey, now);
    }

    private int countWorld(World w) {
        Set<UUID> loaded = new HashSet<>();
        int n = 0;
        for (LivingEntity e : w.getLivingEntities()) {
            if (!FaunaTypes.isManaged(e.getType())) continue;
            loaded.add(e.getUniqueId());
            n++;
        }
        String prefix = w.getName() + ":";
        for (var en : herd.animals.entrySet()) {
            String pen = en.getValue().pen;
            if (pen == null && en.getValue().world == null && !w.equals(Bukkit.getWorlds().get(0))) continue;
            if (pen != null && pen.startsWith(prefix) && !loaded.contains(en.getKey())) n++;
        }
        return n;
    }

    private int chunkCount(Location loc) {
        int n = 0;
        for (Entity e : loc.getWorld().getChunkAt(loc).getEntities()) {
            if (e instanceof LivingEntity le && FaunaTypes.isManaged(le.getType())) n++;
        }
        return n;
    }

    int countIn(World world, long key) {
        Set<UUID> loaded = new HashSet<>();
        int n = 0;
        for (LivingEntity e : world.getLivingEntities()) {
            if (!FaunaTypes.isManaged(e.getType())) continue;
            loaded.add(e.getUniqueId());
            if (FaunaPositions.regionKey(e.getLocation()) == key) n++;
        }
        for (var en : herd.animals.entrySet()) {
            FaunaAnimal a = en.getValue();
            if (a.world == null && a.pen == null && !world.equals(Bukkit.getWorlds().get(0))) continue;
            if (a.world != null && !a.world.equals(world.getName())) continue;
            if (a.pen != null && !a.pen.startsWith(world.getName() + ":")) continue;
            if (a.region == key && !loaded.contains(en.getKey())) n++;
        }
        return n;
    }

    private void spawnIn(World world, long key) {
        int x = (int) (key >> 32) * FaunaPositions.REGION + rng.nextInt(FaunaPositions.REGION);
        int z = (int) (key & 0xffffffffL) * FaunaPositions.REGION + rng.nextInt(FaunaPositions.REGION);
        int y = world.getHighestBlockYAt(x, z) + 1;
        Location spawnLoc = new Location(world, x + 0.5, y, z + 0.5);
        var biome = world.getBiome(spawnLoc);
        String nativeV = FaunaVariants.nativeVariant(spawnLoc);
        EntityType[] types = {EntityType.PIG, EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.RABBIT};
        List<EntityType> allowed = new ArrayList<>();
        for (EntityType t : types) {
            float apt = core.loaded("fauna")
                    ? core.aptitude("fauna", biome, "minecraft:" + t.getKey().getKey(), nativeV)
                    : 1.0f;
            if (apt > 0) allowed.add(t);
        }
        if (allowed.isEmpty()) return;
        if (chunkCount(spawnLoc) >= settings.maxPerChunk) return;
        if (settings.maxPerWorld > 0 && countWorld(world) >= settings.maxPerWorld) return;
        EntityType type = allowed.get(rng.nextInt(allowed.size()));
        Entity spawned = world.spawnEntity(spawnLoc, type);
        FaunaAnimal na = vitality.newAnimal();
        na.world = world.getName();
        na.bx = spawnLoc.getBlockX();
        na.by = spawnLoc.getBlockY();
        na.bz = spawnLoc.getBlockZ();
        na.variant = nativeV;
        FaunaVariants.applyVariant(spawned, nativeV);
        herd.animals.put(spawned.getUniqueId(), na);
        log.accept("{\"ev\":\"spawn\",\"type\":\"" + type + "\",\"variant\":\"" + nativeV + "\"}");
    }
}
