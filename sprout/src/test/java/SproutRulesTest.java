/** Pure forest formula tests. */
public final class SproutRulesTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    public static void main(String[] args) {
        check("permit full", near(SproutRules.permit(0.15, 1.0), 0.15));
        check("permit low", near(SproutRules.permit(0.15, 0.0), 0.06));
        check("permit clamps base", near(SproutRules.permit(2.0, 1.0), 1.0));
        check("foliage empty", near(SproutRules.foliage(0), 0.0));
        check("foliage full", near(SproutRules.foliage(64), 1.0));
        check("foliage caps", near(SproutRules.foliage(128), 1.0));
        check("radius clamp", SproutRules.radius(0) == 1);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
