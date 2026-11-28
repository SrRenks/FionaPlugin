import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class DecayPlugin extends JavaPlugin {
    private DecayModule decay;

    @Override
    public void onEnable() {
        BiomeService service = getServer().getServicesManager().load(BiomeService.class);
        if (service == null) {
            getLogger().severe("FionaCore missing: Decay disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        decay = new DecayModule(this, service);
        decay.enable();
        decay.setAudit(DecayAudit.create(this));
        Objects.requireNonNull(getCommand("decay")).setExecutor(new DecayCommands(decay));
    }

    @Override
    public void onDisable() {
        if (decay != null) decay.disable();
    }
}
