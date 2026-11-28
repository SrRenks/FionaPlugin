import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/** Core: carrega as tabelas de bioma e publica a API no ServicesManager. */
public final class FionaCorePlugin extends JavaPlugin {
    private final BiomeCore core = new BiomeCore();

    @Override
    public void onEnable() {
        File dir = getDataFolder();
        dir.mkdirs();
        boolean fauna = core.load("fauna", new File(dir, "fauna.yml"), new File(dir, "fauna-cache.bin"), "fauna", true);
        boolean flora = core.load("flora", new File(dir, "flora.yml"), new File(dir, "flora-cache.bin"), "flora", false);
        boolean sprout = core.load("sprout", new File(dir, "sprout.yml"), new File(dir, "sprout-cache.bin"), "sprout", false);
        boolean decay = core.loadDecay(new File(dir, "decay.yml"));
        getServer().getServicesManager().register(BiomeService.class, core, this, ServicePriority.Normal);
        getLogger().info("Core: fauna=" + fauna + " flora=" + flora + " sprout=" + sprout + " decay=" + decay);
    }
}
