/** Per-animal state; mutated on the main thread only. */
final class FaunaAnimal {
    double satiety = 0.6, hydration = 0.6, vigor = 0.2, saturation = 0.0;
    long lastDay;
    long waterChecked;
    boolean hasWater;
    String pen;
    double appetite = 0.65;
    boolean vigorPing;
    double px, pz;
    String variant = "temperate";
    double vApt = 1.0;
    boolean greedy;
    long region = Long.MIN_VALUE;
    String world;
    int bx, by, bz;
}
