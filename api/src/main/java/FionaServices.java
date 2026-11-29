import org.bukkit.Bukkit;

import java.util.Objects;

/** Service lookup shared by the feature plugins. */
public final class FionaServices {
    private FionaServices() {
    }

    public static ServerClock clock() {
        return Objects.requireNonNull(Bukkit.getServicesManager().load(ServerClock.class),
                "FionaCore is required: ServerClock not registered");
    }

    public static SeasonService seasons() {
        return Objects.requireNonNull(Bukkit.getServicesManager().load(SeasonService.class),
                "FionaCore is required: SeasonService not registered");
    }

    /** Null when the flora plugin is absent or disabled. */
    public static FloraService flora() {
        return Bukkit.getServicesManager().load(FloraService.class);
    }

    /** Null when the sprout plugin is absent or disabled. */
    public static SproutService sprout() {
        return Bukkit.getServicesManager().load(SproutService.class);
    }
}
