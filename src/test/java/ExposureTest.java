public final class ExposureTest {
    static int pass = 0, fail = 0;

    static void check(String label, double got, double want) {
        boolean ok = Math.abs(got - want) < 1e-9;
        System.out.printf("%s %s = %.3f (esperado %.3f)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        check("ceu aberto", Exposure.factor(15), 1.0);
        check("abrigado", Exposure.factor(0), 0.1);
        check("meia luz", Exposure.factor(8), 0.1 + 0.9 * Math.pow(8.0 / 15.0, 2));
        check("clamp alto", Exposure.factor(99), 1.0);
        check("clamp baixo", Exposure.factor(-5), 0.1);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
