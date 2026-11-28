import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/** Command executor with a permission gate and a single abstract handler. */
public abstract class FionaCommand implements CommandExecutor {
    private final String permission;

    protected FionaCommand(String permission) {
        this.permission = permission;
    }

    @Override
    public final boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!permission.isEmpty() && !sender.hasPermission(permission)) {
            sender.sendMessage("sem permissao: " + permission);
            return true;
        }
        return execute(sender, args);
    }

    protected abstract boolean execute(CommandSender sender, String[] args);
}
