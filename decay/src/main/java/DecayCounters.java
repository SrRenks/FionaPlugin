import java.util.Locale;

/** Runtime counters shown by the decay command. */
public final class DecayCounters {
    public long broken;
    public long cracksSent;
    public long cosmeticWear;
    public long repaired;
    public long particles;

    public String stats(int registered) {
        return String.format(Locale.ROOT,
                "registered=%d broken=%d cracks=%d cosmetic=%d repaired=%d particles=%d",
                registered, broken, cracksSent, cosmeticWear, repaired, particles);
    }
}
