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
}
