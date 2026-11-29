/** Flora module: wraps Crop into the module contract. */
public final class FloraModule implements EcoModule {
    private final Flora flora;

    public FloraModule(org.bukkit.plugin.java.JavaPlugin plugin, BiomeService core) {
        this.flora = new Flora(plugin, core);
    }

    @Override public String id() { return "flora"; }
    @Override public void enable() { flora.register(); }
    @Override public void disable() { }
    public String stats() { return flora.stats(); }
    public Flora flora() { return flora; }
}
