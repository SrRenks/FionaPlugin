/** Pure test of the damage-to-level mapping. */
public final class CrackLevelsTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        check("zero e limpo", CrackLevels.level(0) == 0);
        check("0.05 e nivel 1", CrackLevels.level(0.05) == 1);
        check("0.1 e nivel 1", CrackLevels.level(0.1) == 1);
        check("0.11 e nivel 2", CrackLevels.level(0.11) == 2);
        check("0.99 e nivel 10", CrackLevels.level(0.99) == 10);
        check("1.0 nao passa de 10", CrackLevels.level(1.0) == 10);
        check("ruptura em 1.0", CrackLevels.ruptures(1.0));
        check("sem ruptura em 0.99", !CrackLevels.ruptures(0.99));
        check("nivel para dano", Math.abs(CrackLevels.damageFor(5) - 0.5) < 1e-9);
        check("nivel zero", CrackLevels.damageFor(0) == 0);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
