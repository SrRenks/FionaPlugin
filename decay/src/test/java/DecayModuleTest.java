import java.util.Locale;

/**
 * Pure test (no Bukkit) of DecayModule damage accumulation: repeats the sweep
 * expression ({@code damage += damagePerHit * rate}, break at
 * {@code damage >= 1.0}) and counts how many hits it takes. Each sweep
 * counts as 1 hit; the module runs 1 sweep per interval (default 60s), so
 * 1 hit = 1200 ticks.
 *
 * Uso: javac --release 21 -d /tmp/dctest src/DecayModuleTest.java
 *      java -cp /tmp/dctest DecayModuleTest
 */
public final class DecayModuleTest {

    private static final double DAMAGE_PER_HIT = 0.25;
    private static final int INTERVAL_SECONDS = 60;
    private static final int TICKS_PER_SECOND = 20;
    private static final int CAP = 1_000;

    public static void main(String[] args) {
        System.out.println("DecayModuleTest — dano/varredura=" + DAMAGE_PER_HIT
                + ", intervalo=" + INTERVAL_SECONDS + "s ("
                + (INTERVAL_SECONDS * TICKS_PER_SECOND) + " ticks por varredura)");

        int failures = 0;
        System.out.println();
        System.out.println("rates exigidos:");
        failures += row(0.3, 14);
        failures += row(1.0, 4);
        failures += row(1.5, 3);

        // Limits: zero rate never breaks; high rate breaks in 1 or 2 hits.
        System.out.println();
        System.out.println("limites (extras):");
        failures += extra(0.0, -1);
        failures += extra(3.0, 2);
        failures += extra(4.0, 1);

        System.out.println();
        System.out.println(failures == 0 ? "RESULTADO: ok" : "RESULTADO: " + failures + " falha(s)");
        if (failures != 0) System.exit(1);
    }

    private static int row(double rate, int expectedHits) {
        Run r = simulate(rate);
        boolean ok = r.hits == expectedHits;
        System.out.printf(Locale.ROOT,
                "  rate=%-4.2f step=%-6.4f hits=%-3s ticks@%ds=%-6d esperado=%-3d %s%n",
                rate, DAMAGE_PER_HIT * rate, r.hits, INTERVAL_SECONDS,
                r.hits < 0 ? 0 : (long) r.hits * INTERVAL_SECONDS * TICKS_PER_SECOND, expectedHits,
                ok ? "ok" : "FALHOU");
        System.out.printf(Locale.ROOT, "    dano: %d hits -> %.4f (anterior %.4f)%n",
                r.hits, r.at, r.before);
        return ok ? 0 : 1;
    }

    private static int extra(double rate, int expectedHits) {
        Run r = simulate(rate);
        boolean ok = r.hits == expectedHits;
        System.out.printf(Locale.ROOT, "  rate=%-4.2f -> %-5s hits (esperado %s) %s%n",
                rate, r.hits < 0 ? "nunca" : String.valueOf(r.hits),
                expectedHits < 0 ? "nunca" : String.valueOf(expectedHits),
                ok ? "ok" : "FALHOU");
        return ok ? 0 : 1;
    }

    /** Same sweep loop: accumulate and break on the first hit with damage >= 1.0. */
    static Run simulate(double rate) {
        double damage = 0.0;
        for (int hits = 1; hits <= CAP; hits++) {
            double before = damage;
            damage += DAMAGE_PER_HIT * rate;
            if (damage >= 1.0) return new Run(hits, before, damage);
        }
        return new Run(-1, damage, damage);
    }

    /** hits until break (-1 = never within CAP), damage before and at the final hit. */
    static final class Run {
        final int hits;
        final double before, at;

        Run(int hits, double before, double at) {
            this.hits = hits;
            this.before = before;
            this.at = at;
        }
    }
}
