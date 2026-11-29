/** Pure formula tests for the crop rules. */
public final class FloraRulesTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    public static void main(String[] args) {
        check("permit full", near(FloraRules.growPermit(0.20, 1.0, 1.0), 0.20));
        check("permit zero aptitude", near(FloraRules.growPermit(0.20, 0.0, 1.0), 0.08));
        check("permit clamps chance", near(FloraRules.growPermit(2.0, 1.0, 1.0), 1.0));
        check("harvest full", near(FloraRules.harvestMultiplier(0, 1.0), 1.3));
        check("harvest fatigue 10", near(FloraRules.harvestMultiplier(10, 0.0), 0.95));
        check("harvest floor 0.6", near(FloraRules.harvestMultiplier(100, 0.0), 0.6));
        check("bonus floor", FloraRules.bonusUnits(1.9, 0.99) == 0);
        check("bonus fractional", FloraRules.bonusUnits(1.9, 0.5) == 1);
        check("drought exact", FloraRules.drought(3, 3));
        check("drought below", !FloraRules.drought(2, 3));
        check("drought clamps limit", FloraRules.drought(1, 0));
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
