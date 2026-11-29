import org.bukkit.configuration.file.YamlConfiguration;

/** Config clamps and defaults without a server. */
public final class FaunaSettingsTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        FaunaSettings defaults = FaunaSettings.from(new YamlConfiguration());
        check("default day seconds", defaults.daySeconds == 20);
        check("default k", defaults.k == 20);
        check("default pair cap", defaults.maxPerPairPerDay == 1);
        check("default chunk cap", defaults.maxPerChunkPerDay == 4);
        check("default min fat", Math.abs(defaults.minFat - 0.5) < 1e-9);
        check("default pen chance", Math.abs(defaults.penBreedChance - 0.04) < 1e-9);

        YamlConfiguration bad = new YamlConfiguration();
        bad.set("day-seconds", 0);
        bad.set("k", -5);
        bad.set("pen.max-animals", 0);
        bad.set("breeding.max-per-pair-per-day", -1);
        bad.set("pen.breed-chance", 4.0);
        bad.set("breeding.min-vigor", 2.0);
        bad.set("water.radius", 0);
        FaunaSettings clamped = FaunaSettings.from(bad);
        check("day seconds >=1", clamped.daySeconds == 1);
        check("k >=0", clamped.k == 0);
        check("pen max >=1", clamped.penMax == 1);
        check("pair cap >=0", clamped.maxPerPairPerDay == 0);
        check("pen chance <=1", clamped.penBreedChance == 1.0);
        check("min fat <=1", clamped.minFat == 1.0);
        check("water radius >=1", clamped.waterRadius == 1.0);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
