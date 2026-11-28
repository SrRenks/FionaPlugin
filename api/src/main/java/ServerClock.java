/** Monotonic clock measured in server ticks; it only advances while the server runs. */
public interface ServerClock {
    long ticks();

    default long seconds() {
        return ticks() / 20L;
    }

    /** Minecraft day of 24,000 ticks. */
    default long days() {
        return ticks() / 24_000L;
    }
}
