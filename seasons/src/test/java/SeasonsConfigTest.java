import org.bukkit.configuration.file.YamlConfiguration;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
public final class SeasonsConfigTest {
    static int pass = 0, fail = 0;
    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }
    public static void main(String[] args) throws Exception {
        try (var in = SeasonsConfigTest.class.getResourceAsStream("/config.yml")) {
            check("config resource", in != null);
            if (in == null) return;
            try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                var cfg = YamlConfiguration.loadConfiguration(r);
                check("enabled", cfg.getBoolean("seasons.enabled", false));
                check("days", cfg.getInt("seasons.days-per-season") == 28);
                check("start", "SPRING".equals(cfg.getString("seasons.start")));
            }
        }
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
