import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/** Reads the shipped config without a server. */
public final class FloraConfigTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) throws Exception {
        try (var in = FloraConfigTest.class.getResourceAsStream("/config.yml")) {
            check("config resource", in != null);
            if (in == null) return;
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                var config = YamlConfiguration.loadConfiguration(reader);
                check("crop.enabled default", config.getBoolean("crop.enabled", false));
                check("crop.base-chance", Math.abs(config.getDouble("crop.base-chance") - 0.20) < 1e-9);
                check("crop.dry-limit", config.getInt("crop.dry-limit") == 3);
            }
        }
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
