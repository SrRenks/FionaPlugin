/** Shared server clock; the core plugin advances it every second. */
public final class CoreClock implements ServerClock {
    private long ticks;

    @Override
    public long ticks() {
        return ticks;
    }

    public void advance(long amount) {
        ticks += amount;
    }

    public void restore(long value) {
        ticks = Math.max(0L, value);
    }
}
