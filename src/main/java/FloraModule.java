/** Flora module: wraps Crop into the module contract. */
public final class FloraModule implements EcoModule {
    private final Crop crop;

    public FloraModule(org.bukkit.plugin.java.JavaPlugin plugin, BiomeService core) {
        this.crop = new Crop(plugin, core);
    }

    @Override public String id() { return "flora"; }
    @Override public void enable() { crop.register(); }
    @Override public void disable() { }
    public String stats() { return crop.stats(); }
}
