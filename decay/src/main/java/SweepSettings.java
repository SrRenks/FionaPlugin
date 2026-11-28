/**
 * Immutable snapshot of the config knobs one sweep reads. The module builds it
 * on enable and hands it to {@link SweepEngine}; the values do not change while
 * the plugin stays enabled.
 *
 * <p>The nine components exceed the four-parameter budget on purpose: it is one
 * flat config record read only in {@code DecayModule.sweepSettings()}, and
 * splitting it into nested records would move one config over three types.</p>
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
}
