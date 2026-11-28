import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class FaunaPlugin extends JavaPlugin implements CommandExecutor {
    private FaunaModule fauna;

    @Override
    public void onEnable() {
        BiomeService service = getServer().getServicesManager().load(BiomeService.class);
        if (service == null) {
            getLogger().severe("FionaCore missing: Fauna disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        fauna = new FaunaModule(this, service);
        fauna.enable();
        Objects.requireNonNull(getCommand("fauna")).setExecutor(this);
    }

    @Override
    public void onDisable() {
        if (fauna != null) fauna.disable();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        fauna.handleCommand(sender, args);
        return true;
    }
}
