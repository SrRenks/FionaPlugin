/** Pure test of the worst-first clay allocation. */
public final class CrackRepairTest {
    static int pass = 0, fail = 0;

    static void check(String label, int[] got, int[] want) {
        boolean ok = java.util.Arrays.equals(got, want);
        System.out.printf("%s %s = %s (esperado %s)%n", ok ? "PASS" : "FAIL", label,
                java.util.Arrays.toString(got), java.util.Arrays.toString(want));
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        double[] d = {0.7, 0.2, 0.9, 0.0};
        check("pior primeiro", CrackRepair.worstFirst(d, 2, 0.1), new int[]{2, 0});
        check("um nivel so", CrackRepair.worstFirst(d, 5, 0.1), new int[]{2, 0, 1});
        check("nada acima do nivel", CrackRepair.worstFirst(new double[]{0.05, 0.09}, 2, 0.1), new int[]{});
        check("empate escolhe primeiro", CrackRepair.worstFirst(new double[]{0.3, 0.3}, 1, 0.1), new int[]{0});
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
