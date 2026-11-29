public final class FaunaFeedingTest {
    static int pass = 0, fail = 0;
    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }
    public static void main(String[] args) {
        check("same block", FaunaFeeding.near(0, 0, 0, 0, 0, 0));
        check("one block side", FaunaFeeding.near(1, 0, 0, 0, 0, 0));
        check("one block up", FaunaFeeding.near(0, 1, 0, 0, 0, 0));
        check("two blocks no", !FaunaFeeding.near(2, 0, 0, 0, 0, 0));
        check("diagonal one", FaunaFeeding.near(1, 1, 0, 0, 0, 0));
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
