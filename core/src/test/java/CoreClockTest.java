/** Pure test of the shared clock. */
public final class CoreClockTest {
    static int pass = 0, fail = 0;

    static void check(String label, long got, long want) {
        boolean ok = got == want;
        System.out.printf("%s %s = %d (esperado %d)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        CoreClock clock = new CoreClock();
        check("inicio", clock.ticks(), 0);
        clock.advance(20);
        check("1 segundo", clock.ticks(), 20);
        check("segundos", clock.seconds(), 1);
        clock.advance(24_000);
        check("1 dia", clock.days(), 1);
        clock.restore(5);
        check("restore", clock.ticks(), 5);
        clock.restore(-10);
        check("restore negativo", clock.ticks(), 0);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
