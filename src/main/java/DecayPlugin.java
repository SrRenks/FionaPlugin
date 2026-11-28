import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class DecayPlugin extends JavaPlugin implements CommandExecutor {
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
        Objects.requireNonNull(getCommand("decay")).setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("decay: " + decay.stats());
        return true;
    }
}
