/**
 * Immutable snapshot of the config knobs one sweep reads. The module builds it
 * on enable and hands it to {@link SweepEngine}; the values do not change while
 * the plugin stays enabled.
 */
record SweepSettings(
        long intervalSeconds,
        double damagePerHit,
        double cosmeticChance,
        boolean houseDetection,
        double houseProtection,
        double junkMultiplier,
        double decorativeProtection,
        String decorativeMode,
        String redstoneMode) {

    /** Mirrors the config defaults so the module answers before {@code enable()}. */
    static SweepSettings defaults() {
        return new SweepSettings(7_200L, 0.02, 0.005, true, 0.3, 2.0, 0.15, "normal", "protect");
    }
}
