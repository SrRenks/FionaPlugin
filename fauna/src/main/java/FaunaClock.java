/** Simulated day clock: the server clock plus the fast-forward offset. */
final class FaunaClock {
    private final long daySeconds;
    private long baseDay;
    private long offset;

    FaunaClock(long daySeconds) {
        this.daySeconds = daySeconds;
    }

    long nowDay() {
        return baseDay + (FionaServices.clock().ticks() + offset) / (20L * daySeconds);
    }

    void baseDay(long day) {
        this.baseDay = day;
    }

    void addOffset(long ticks) {
        offset += ticks;
    }
}
