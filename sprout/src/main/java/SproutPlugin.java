import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class SproutPlugin extends JavaPlugin implements CommandExecutor {
    private SproutModule sprout;

    @Override
    public void onEnable() {
        BiomeService service = getServer().getServicesManager().load(BiomeService.class);
        if (service == null) {
            getLogger().severe("FionaCore missing: Sprout disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        sprout = new SproutModule(this, service);
        sprout.enable();
        Objects.requireNonNull(getCommand("sprout")).setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("sprout: " + sprout.stats());
        return true;
    }
}
