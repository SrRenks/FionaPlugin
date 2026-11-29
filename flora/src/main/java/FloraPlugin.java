import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class FloraPlugin extends JavaPlugin implements CommandExecutor {
    private FloraModule flora;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        BiomeService service = getServer().getServicesManager().load(BiomeService.class);
        if (service == null) {
            getLogger().severe("FionaCore missing: Flora disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        flora = new FloraModule(this, service);
        flora.enable();
        getServer().getServicesManager().register(FloraService.class, flora.flora(), this, ServicePriority.Normal);
        Objects.requireNonNull(getCommand("flora")).setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("flora: " + flora.stats());
        return true;
    }
}
