import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

/** Core: carrega as tabelas de bioma e publica a API no ServicesManager. */
public final class FionaCorePlugin extends JavaPlugin implements org.bukkit.command.CommandExecutor {
    private final BiomeCore core = new BiomeCore();
    private final CoreClock clock = new CoreClock();

    @Override
    public void onEnable() {
        core.setWarningSink(getLogger()::warning);
        File dir = getDataFolder();
        dir.mkdirs();
        for (String name : new String[]{"fauna.yml", "flora.yml", "sprout.yml", "decay.yml"}) {
            File file = new File(dir, name);
            if (file.isFile()) continue;
            try {
                saveResource(name, false);
            } catch (IllegalArgumentException ex) {
                getLogger().warning("missing default resource " + name);
            }
        }
        boolean fauna = core.load("fauna", new File(dir, "fauna.yml"), new File(dir, "fauna-cache.bin"), "fauna", true);
        boolean flora = core.load("flora", new File(dir, "flora.yml"), new File(dir, "flora-cache.bin"), "flora", false);
        boolean sprout = core.load("sprout", new File(dir, "sprout.yml"), new File(dir, "sprout-cache.bin"), "sprout", false);
        boolean decay = core.loadDecay(new File(dir, "decay.yml"));
        getServer().getServicesManager().register(BiomeService.class, core, this, ServicePriority.Normal);
        getServer().getServicesManager().register(ServerClock.class, clock, this, ServicePriority.Normal);
        getServer().getServicesManager().register(SeasonService.class, new NoopSeasonService(), this, ServicePriority.Normal);
        getServer().getScheduler().runTaskTimer(this, () -> clock.advance(20L), 20L, 20L);
        loadClock();
        getServer().getScheduler().runTaskTimer(this, this::saveClock, 6000L, 6000L);
        java.util.Objects.requireNonNull(getCommand("fiona")).setExecutor(this);
        getLogger().info("Core: fauna=" + fauna + " flora=" + flora + " sprout=" + sprout + " decay=" + decay);
    }

    @Override
    public void onDisable() {
        saveClock();
    }

    private void loadClock() {
        File f = new File(getDataFolder(), "clock.yml");
        if (!f.isFile()) return;
        clock.restore(YamlConfiguration.loadConfiguration(f).getLong("ticks", 0L));
    }

    private void saveClock() {
        try {
            YamlConfiguration y = new YamlConfiguration();
            y.set("ticks", clock.ticks());
            y.save(new File(getDataFolder(), "clock.yml"));
        } catch (Exception ex) {
            getLogger().warning("clock save failed: " + ex.getMessage());
        }
    }

    @Override
    public boolean onCommand(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command,
                             String label, String[] args) {
        sender.sendMessage("Fiona: fauna=" + core.loaded("fauna") + " flora=" + core.loaded("flora")
                + " sprout=" + core.loaded("sprout") + " decay-load=" + core.hasDecay()
                + " biomes=" + core.biomeCount() + " species=" + core.speciesCount()
                + " plugins=" + getServer().getPluginManager().getPlugins().length
                + " clock=" + clock.ticks() + "t season="
                + FionaServices.seasons().season(getServer().getWorlds().get(0)));
        return true;
    }
}
