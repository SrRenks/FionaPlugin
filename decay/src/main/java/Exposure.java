/**
 * Weather exposure from sky light. Open sky is full speed; a roof, a cave or a
 * basement drops it to the sheltered floor, which is what makes underground
 * builds safer and houses decay from the outside in.
 */
public final class Exposure {
    public static final double SHELTERED = 0.1;

    private Exposure() {
    }

    /** factor for sky light 0..15: 0.1 at 0, 1.0 at 15, quadratic in between. */
    public static double factor(int skyLight) {
        int light = Math.max(0, Math.min(15, skyLight));
        double t = light / 15.0;
        return SHELTERED + (1.0 - SHELTERED) * (t * t);
    }
}
