/** Pure test of the elapsed-tick damage settlement. */
public final class DecayMathTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        check("um intervalo", Math.abs(DecayModule.damageFor(1200, 60, 0.1, 0.5) - 0.05) < 1e-9);
        check("meio intervalo", Math.abs(DecayModule.damageFor(600, 60, 0.1, 0.5) - 0.025) < 1e-9);
        check("tempo zero", DecayModule.damageFor(0, 60, 0.1, 0.5) == 0);
        check("intervalo zero", DecayModule.damageFor(1200, 0, 0.1, 0.5) == 0);
        check("taxa zero", DecayModule.damageFor(1200, 60, 0.1, 0) == 0);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
