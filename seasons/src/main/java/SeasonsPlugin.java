import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class SeasonsPlugin extends JavaPlugin implements CommandExecutor {
    private SeasonsModule module;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ServerClock clock = getServer().getServicesManager().load(ServerClock.class);
        if (clock == null) {
            getLogger().severe("FionaCore missing: Seasons disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        module = new SeasonsModule(this, clock::days);
        module.enable();
        if (module.enabled()) {
            getServer().getServicesManager().register(SeasonService.class, module, this, ServicePriority.Normal);
        }
        Objects.requireNonNull(getCommand("seasons")).setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        var world = sender instanceof org.bukkit.entity.Player p ? p.getWorld()
                : getServer().getWorlds().get(0);
        sender.sendMessage("seasons: " + module.stats(world));
        return true;
    }
}
