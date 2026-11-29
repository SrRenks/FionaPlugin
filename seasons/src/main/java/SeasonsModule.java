import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.function.LongSupplier;

/** Season service backed by the core clock. */
public final class SeasonsModule implements SeasonService {
    private final JavaPlugin plugin;
    private final LongSupplier days;
    private SeasonsSettings settings;
    private SeasonCalendar calendar;

    public SeasonsModule(JavaPlugin plugin, LongSupplier days) {
        this.plugin = plugin;
        this.days = days;
    }

    public void enable() {
        settings = SeasonsSettings.from(plugin.getConfig());
        calendar = new SeasonCalendar(settings.daysPerSeason(), settings.start());
        if (settings.enabled()) {
            plugin.getLogger().info("Seasons: enabled (" + settings.daysPerSeason()
                    + " days/season, start " + settings.start() + ")");
        } else {
            plugin.getLogger().info("Seasons: disabled");
        }
    }

    public boolean enabled() { return settings != null && settings.enabled(); }

    @Override
    public Season season(World world) {
        if (!enabled() || world == null) return Season.NONE;
        return calendar.season(days.getAsLong());
    }

    @Override
    public double progress(World world) {
        if (!enabled() || world == null) return 0.0;
        return calendar.progress(days.getAsLong());
    }

    @Override
    public double growthFactor(World world) {
        return SeasonFactors.growth(season(world));
    }

    @Override
    public double breedingFactor(World world) {
        return SeasonFactors.breeding(season(world));
    }

    @Override
    public double decayFactor(World world) {
        return SeasonFactors.decay(season(world));
    }

    public String stats(World world) {
        if (!enabled()) return "season=NONE (disabled)";
        long day = days.getAsLong();
        return "season=" + season(world) + " progress=" + String.format(java.util.Locale.ROOT, "%.2f", progress(world))
                + " day=" + calendar.seasonDay(day) + "/" + calendar.daysPerSeason()
                + " next=" + calendar.daysUntilNext(day) + "d";
    }
}
