import org.bukkit.configuration.file.FileConfiguration;

/** Validated seasons config. */
record SeasonsSettings(boolean enabled, int daysPerSeason, Season start) {
    static SeasonsSettings from(FileConfiguration config) {
        boolean enabled = config.getBoolean("seasons.enabled", true);
        int days = Math.max(1, Math.min(365, config.getInt("seasons.days-per-season", 28)));
        String raw = config.getString("seasons.start", "SPRING");
        Season start;
        try {
            start = Season.valueOf(raw == null ? "SPRING" : raw.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            start = Season.SPRING;
        }
        if (start == Season.NONE) start = Season.SPRING;
        return new SeasonsSettings(enabled, days, start);
    }
}
