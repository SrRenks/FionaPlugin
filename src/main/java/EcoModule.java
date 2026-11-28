/** Minimal module contract for the Fiona ecosystem. */
public interface EcoModule {
    String id();

    void enable();

    void disable();

    default void tick() {}
}
