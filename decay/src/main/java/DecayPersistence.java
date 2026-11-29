import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Saves the registry and the hotspots to {@code decay-state.yml} and restores
 * them on boot. Blocks keep material, kind, damage and {@code lastTick}; a
 * hotspot keeps its box, counters, cracked flag, dormancy and signals.
 */
final class DecayPersistence {

    /** Files, worlds and state the persistence reads. */
    record Wiring(File folder, Server server, Map<String, Strain> registered,
                  StructureTracker structures, HotspotService hotspots) {
    }

    /** Classification and clock stay in the module. */
    interface Hooks {
        void classify(StructureTracker.Cluster cluster, String worldName);

        long nowTicks();

        long simulatedOffset();

        void simulatedOffset(long ticks);

        void info(String message);

        void warn(String message);
    }

    private static final String FILE_NAME = "decay-state.yml";

    private final File folder;
    private final Server server;
    private final Map<String, Strain> registered;
    private final StructureTracker structures;
    private final HotspotService hotspots;
    private final Hooks hooks;
    private long lastSave;

    DecayPersistence(Wiring wiring, Hooks hooks) {
        this.folder = wiring.folder();
        this.server = wiring.server();
        this.registered = wiring.registered();
        this.structures = wiring.structures();
        this.hotspots = wiring.hotspots();
        this.hooks = hooks;
    }

    void load() {
        File f = new File(folder, FILE_NAME);
        if (!f.isFile()) return;
        try {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            hooks.simulatedOffset(y.getLong("offsetTicks", 0L));
            ConfigurationSection root = y.getConfigurationSection("blocks");
            if (root == null) {
                loadHotspots(y);
                return;
            }
            for (String k : root.getKeys(false)) {
                String[] p = k.split(":");
                if (p.length != 4) continue;
                int x = Integer.parseInt(p[1]), yy = Integer.parseInt(p[2]), z = Integer.parseInt(p[3]);
                Material m = Material.matchMaterial(root.getString(k + ".material", "OAK_PLANKS"));
                if (m == null) continue;
                Strain s = new Strain(p[0], x, yy, z, m, root.getInt(k + ".kind", 0));
                s.damage = root.getDouble(k + ".damage", 0);
                s.lastTick = root.getLong(k + ".lastTick", 0L);
                if (s.lastTick <= 0) s.lastTick = hooks.nowTicks();
                registered.put(k, s);
                structures.add(s.world, x, yy, z);
            }
            Map<Integer, String> clusterWorlds = new HashMap<>();
            for (Strain s : registered.values()) {
                StructureTracker.Cluster c = structures.at(s.world, s.x, s.y, s.z);
                if (c != null) clusterWorlds.putIfAbsent(c.id, s.world);
            }
            for (StructureTracker.Cluster c : structures.clusters().values()) {
                String world = clusterWorlds.get(c.id);
                if (world != null) hooks.classify(c, world);
            }
            loadHotspots(y);
            hooks.info("Decay: restored " + registered.size() + " blocks, "
                    + structures.clusterCount() + " structures");
        } catch (Exception ex) {
            hooks.warn("Decay: load failed " + ex.getMessage());
        }
    }

    void save() {
        try {
            YamlConfiguration y = new YamlConfiguration();
            y.set("offsetTicks", hooks.simulatedOffset());
            for (Strain s : registered.values()) {
                String path = "blocks." + s.world + ":" + s.x + ":" + s.y + ":" + s.z;
                y.set(path + ".material", s.material.name());
                y.set(path + ".kind", s.kind);
                y.set(path + ".damage", s.damage);
                y.set(path + ".lastTick", s.lastTick);
            }
            saveHotspots(y);
            File f = new File(folder, FILE_NAME);
            f.getParentFile().mkdirs();
            y.save(f);
            lastSave = System.currentTimeMillis();
        } catch (Exception ex) {
            hooks.warn("Decay: save failed " + ex.getMessage());
        }
    }

    /** Periodic save: at most once a minute. */
    void saveIfDue() {
        if (System.currentTimeMillis() - lastSave > 60_000) save();
    }

    private void saveHotspots(YamlConfiguration y) {
        for (Hotspot h : hotspots.all()) {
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
            for (Map.Entry<Long, Integer> e : h.signals().entrySet()) {
                int[] p = HouseClassifier.unkey(e.getKey());
                signals.append(p[0]).append(',').append(p[1]).append(',')
                        .append(p[2]).append(',').append(e.getValue()).append(';');
            }
            y.set(path + ".signals", signals.toString());
        }
    }

    private void loadHotspots(YamlConfiguration y) {
        ConfigurationSection root = y.getConfigurationSection("hotspots");
        if (root == null) return;
        for (String k : root.getKeys(false)) {
            String[] parts = k.split(":");
            if (parts.length != 4) continue;
            World world = server.getWorld(parts[0]);
            if (world == null) continue;
            int x = Integer.parseInt(parts[1]), yy = Integer.parseInt(parts[2]), z = Integer.parseInt(parts[3]);
            StructureTracker.Cluster c = structures.at(parts[0], x, yy, z);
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
            hotspots.add(h);
        }
    }
}
