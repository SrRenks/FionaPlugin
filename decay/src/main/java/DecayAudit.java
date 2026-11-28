import org.bukkit.block.BlockState;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;

/** Optional CoreProtect sink; every call is best effort and can deactivate. */
public final class DecayAudit {
    private final Object api;
    private final Method removal;
    private boolean active = true;
    private long sent;
    private long failed;

    private DecayAudit(Object api, Method removal) {
        this.api = api;
        this.removal = removal;
    }

    public static DecayAudit create(JavaPlugin plugin) {
        try {
            Plugin coreProtect = plugin.getServer().getPluginManager().getPlugin("CoreProtect");
            if (coreProtect == null) return null;
            Object api = coreProtect.getClass().getMethod("getAPI").invoke(coreProtect);
            Method method = api.getClass().getMethod("logRemoval", String.class, BlockState.class);
            return new DecayAudit(api, method);
        } catch (Throwable ex) {
            plugin.getLogger().warning("CoreProtect API unavailable: " + ex.getMessage());
            return null;
        }
    }

    public void removal(BlockState state) {
        if (!active) return;
        try {
            removal.invoke(api, "#decay", state);
            sent++;
        } catch (Throwable ex) {
            active = false;
            failed++;
        }
    }

    public boolean active() {
        return active;
    }

    public String stats() {
        return "audit sent=" + sent + " failed=" + failed + " active=" + active;
    }
}
