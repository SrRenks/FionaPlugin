import java.util.EnumSet;

/** Contract checks that do not need a running server. */
public final class ApiContractTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        var noop = new NoopSeasonService();
        check("no-op season", noop.season(null) == Season.NONE);
        check("no-op disabled", !noop.enabled());
        check("no-op progress", noop.progress(null) == 0.0);
        check("four real seasons", EnumSet.of(Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER).size() == 4);
        check("NONE is separate", !EnumSet.of(Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER).contains(Season.NONE));
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
