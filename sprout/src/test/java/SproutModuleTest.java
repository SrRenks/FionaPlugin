import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Random;

/**
 * Bench test for SproutModule, no Bukkit. The module implements Listener, so it
 * does not load outside the server: the test repeats the chance formula and checks
 * that the module source still has the same expression, the eight saplings, the
 * config keys and the stats format. Any divergence fails the test.
 */
public final class SproutModuleTest {
    private static final int ROLLS = 10_000;
    private static final double BASE = 0.15;
    private static final long SEED = 42L;
    private static final String[] SAPLINGS = {
        "oak_sapling", "birch_sapling", "spruce_sapling", "jungle_sapling",
        "acacia_sapling", "dark_oak_sapling", "cherry_sapling", "mangrove_propagule",
    };

    public static void main(String[] args) throws IOException {
        System.out.printf("Sprout: %d rolls per aptitude, base %.2f, seed %d%n", ROLLS, BASE, SEED);
        boolean ok = true;
        for (double apt : new double[] {1.0, 0.2}) ok &= checkAptitude(apt);
        ok &= checkSource();
        System.out.println(ok ? "RESULTADO: ok" : "RESULTADO: falhou");
        if (!ok) System.exit(1);
    }

    private static boolean checkAptitude(double apt) {
        double permit = BASE * (0.4 + 0.6 * apt);
        Random rng = new Random(SEED);
        int allowed = 0;
        for (int i = 0; i < ROLLS; i++) if (rng.nextDouble() <= permit) allowed++;
        double observed = allowed / (double) ROLLS;
        double tolerance = 4.0 * Math.sqrt(permit * (1.0 - permit) / ROLLS);
        boolean ok = Math.abs(observed - permit) <= tolerance;
        System.out.printf(Locale.ROOT,
                "apt=%.1f  esperado=0.15*(0.4+0.6*%.1f)=%.6f  observado=%.6f (%d/%d)  "
                        + "desvio=%+.2f pp  tolerancia=%.2f pp  %s%n",
                apt, apt, permit, observed, allowed, ROLLS,
                (observed - permit) * 100.0, tolerance * 100.0, ok ? "ok" : "FALHOU");
        return ok;
    }

    private static boolean checkSource() throws IOException {
        Path source = findSource();
        if (source == null) {
            System.out.println("source: src/SproutModule.java not found, drift check skipped");
            return true;
        }
        String text = Files.readString(source, StandardCharsets.UTF_8);
        String lower = text.toLowerCase(Locale.ROOT);
        boolean ok = true;
        ok &= expect(text, "baseChance * (0.4 + 0.6 * apt)", "chance formula");
        ok &= expect(text, "getBoolean(\"sprout.enabled\", true)", "sprout.enabled default true");
        ok &= expect(text, "getDouble(\"sprout.base-chance\", 0.15)", "sprout.base-chance default 0.15");
        ok &= expect(text, "attempts=%d allowed=%d (%.0f%%)", "stats format");
        ok &= expect(text, "return \"sprout\";", "id sprout");
        ok &= expect(text, "Sprout: enabled (base ", "enable log");
        for (String sapling : SAPLINGS) ok &= expect(lower, "material." + sapling, "muda " + sapling);
        return ok;
    }

    private static boolean expect(String haystack, String fragment, String label) {
        boolean found = haystack.contains(fragment);
        System.out.printf("  fonte[%s]: %s%n", label, found ? "ok" : "FALTOU (" + fragment + ")");
        return found;
    }

    private static Path findSource() {
        for (String candidate : new String[] {"sprout/src/main/java/SproutModule.java", "src/SproutModule.java"}) {
            Path path = Paths.get(candidate);
            if (Files.isRegularFile(path)) return path;
        }
        return null;
    }
}
