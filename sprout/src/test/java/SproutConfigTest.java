import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/** Reads the shipped Sprout config without a server. */
public final class SproutConfigTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) throws Exception {
        try (var in = SproutConfigTest.class.getResourceAsStream("/config.yml")) {
            check("config resource", in != null);
            if (in == null) return;
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                var config = YamlConfiguration.loadConfiguration(reader);
                check("sprout.enabled default", config.getBoolean("sprout.enabled", false));
                check("sprout.base-chance", Math.abs(config.getDouble("sprout.base-chance") - 0.15) < 1e-9);
                check("sprout.density", config.getBoolean("sprout.density", false));
                check("min-tree-distance", config.getInt("sprout.min-tree-distance") == 3);
            }
        }
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
