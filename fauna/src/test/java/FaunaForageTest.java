/** Pure tests for the foraging formulas. */
public final class FaunaForageTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        check("sem comida não pasta", !FaunaForage.grazes(0.0, 0.0));
        check("comida baixa não pasta", !FaunaForage.grazes(0.49, 0.1));
        check("comida média pasta", FaunaForage.grazes(0.5, 0.49));
        check("rolagem alta não pasta", !FaunaForage.grazes(1.0, 0.5));
        check("folhagem zero", Math.abs(FaunaForage.vigorMultiplier(0.0) - 0.9) < 1e-9);
        check("folhagem cheia", Math.abs(FaunaForage.vigorMultiplier(1.0) - 1.0) < 1e-9);
        check("folhagem fora da faixa", Math.abs(FaunaForage.vigorMultiplier(2.0) - 1.0) < 1e-9);
        check("comida zero na reprodução", Math.abs(FaunaForage.breedingMultiplier(0.0) - 0.9) < 1e-9);
        check("comida cheia na reprodução", Math.abs(FaunaForage.breedingMultiplier(1.0) - 1.0) < 1e-9);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
