/** Default gameplay multipliers for each season. */
final class SeasonFactors {
    private SeasonFactors() {
    }

    static double growth(Season season) {
        return switch (season) {
            case SPRING -> 1.10;
            case SUMMER -> 1.00;
            case AUTUMN -> 0.80;
            case WINTER -> 0.40;
            default -> 1.0;
        };
    }

    static double breeding(Season season) {
        return switch (season) {
            case SPRING -> 1.10;
            case SUMMER -> 1.00;
            case AUTUMN -> 0.90;
            case WINTER -> 0.70;
            default -> 1.0;
        };
    }

    static double decay(Season season) {
        return switch (season) {
            case SPRING -> 0.90;
            case SUMMER -> 1.00;
            case AUTUMN -> 1.10;
            case WINTER -> 0.80;
            default -> 1.0;
        };
    }
}
