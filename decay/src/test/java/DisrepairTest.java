public final class DisrepairTest {
    static int pass = 0, fail = 0;

    static void check(String label, int got, int want) {
        boolean ok = got == want;
        System.out.printf("%s %s = %d (esperado %d)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        check("vinhas volume 16", Disrepair.vinesFor(16), 2);
        check("vinhas volume 120", Disrepair.vinesFor(120), 15);
        check("vinhas volume 600", Disrepair.vinesFor(600), 20);
        check("teias volume 16", Disrepair.websFor(16), 1);
        check("teias volume 120", Disrepair.websFor(120), 8);
        check("teias volume 600", Disrepair.websFor(600), 10);
        check("piso vinhas", Disrepair.vinesFor(0), 1);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
