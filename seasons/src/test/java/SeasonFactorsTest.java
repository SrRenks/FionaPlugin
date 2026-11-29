public final class SeasonFactorsTest {
    static int pass = 0, fail = 0;
    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }
    static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }
    public static void main(String[] args) {
        check("spring growth", near(SeasonFactors.growth(Season.SPRING), 1.10));
        check("winter growth", near(SeasonFactors.growth(Season.WINTER), 0.40));
        check("none growth", near(SeasonFactors.growth(Season.NONE), 1.0));
        check("spring breeding", near(SeasonFactors.breeding(Season.SPRING), 1.10));
        check("winter breeding", near(SeasonFactors.breeding(Season.WINTER), 0.70));
        check("autumn decay", near(SeasonFactors.decay(Season.AUTUMN), 1.10));
        check("spring decay", near(SeasonFactors.decay(Season.SPRING), 0.90));
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
