/** Pure tests for riding and product formulas (no Bukkit). */
public final class FaunaFormulaTest {
    static double rideFactor(double saturation, double vigor) {
        return 0.75 + 0.25 * saturation + 0.20 * vigor;
    }

    static int woolBonus(double vigor) {
        return (int) Math.floor(vigor * 2.0);
    }

    static boolean milkAllowed(double vigor) {
        return vigor >= 0.30;
    }

    static int pass = 0, fail = 0;

    static void check(String label, double got, double want) {
        boolean ok = Math.abs(got - want) < 1e-9;
        System.out.printf("%s %s = %.3f (esperado %.3f)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        check("ride(1.0,1.0)", rideFactor(1.0, 1.0), 1.20);
        check("ride(0.0,0.2)", rideFactor(0.0, 0.2), 0.79);
        check("ride(0.5,0.5)", rideFactor(0.5, 0.5), 0.975);
        check("ride(1.0,0.2)", rideFactor(1.0, 0.2), 1.04);
        check("wool(0.30)", woolBonus(0.30), 0);
        check("wool(0.60)", woolBonus(0.60), 1);
        check("wool(1.00)", woolBonus(1.00), 2);
        check("milk(0.29)", milkAllowed(0.29) ? 1 : 0, 0);
        check("milk(0.30)", milkAllowed(0.30) ? 1 : 0, 1);
        check("milk(0.85)", milkAllowed(0.85) ? 1 : 0, 1);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
