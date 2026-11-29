import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Persists the herd and the simulated day in state.yml. */
final class FaunaPersistence {
    private final JavaPlugin plugin;
    private final FaunaHerd herd;
    private final LongSupplier nowDay;
    private final LongConsumer baseDay;

    FaunaPersistence(JavaPlugin plugin, FaunaHerd herd, LongSupplier nowDay, LongConsumer baseDay) {
        this.plugin = plugin;
        this.herd = herd;
        this.nowDay = nowDay;
        this.baseDay = baseDay;
    }

    void load() {
        File f = stateFile();
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        long day = y.getLong("day", 0);
        baseDay.accept(day);
        for (String id : y.getKeys(false)) {
            if (id.equals("day") || id.equals("pens")) continue;
            FaunaAnimal a = new FaunaAnimal();
            a.satiety = y.getDouble(id + ".food", 0.6);
            a.hydration = y.getDouble(id + ".water", 0.6);
            a.vigor = y.getDouble(id + ".vigor", y.getDouble(id + ".fat", 0.2));
            a.lastDay = y.getLong(id + ".lastDay", day);
            a.hasWater = y.getBoolean(id + ".hasWater", false);
            a.pen = y.getString(id + ".pen", null);
            a.region = y.getLong(id + ".region", Long.MIN_VALUE);
            a.world = y.getString(id + ".world", null);
            if (a.world == null && a.pen != null) {
                int colon = a.pen.indexOf(':');
                if (colon > 0) a.world = a.pen.substring(0, colon);
            }
            herd.animals.put(UUID.fromString(id), a);
        }
        herd.pens.addAll(y.getStringList("pens"));
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("day", nowDay.getAsLong());
        for (var en : herd.animals.entrySet()) {
            String b = en.getKey().toString();
            FaunaAnimal a = en.getValue();
            y.set(b + ".food", a.satiety);
            y.set(b + ".water", a.hydration);
            y.set(b + ".vigor", a.vigor);
            y.set(b + ".lastDay", a.lastDay);
            y.set(b + ".hasWater", a.hasWater);
            y.set(b + ".pen", a.pen);
            y.set(b + ".region", a.region);
            y.set(b + ".world", a.world);
        }
        y.set("pens", new ArrayList<>(herd.pens));
        try { y.save(stateFile()); } catch (Exception ignored) {}
    }

    private File stateFile() {
        return new File(plugin.getDataFolder(), "state.yml");
    }
}
