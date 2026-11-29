import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Validates the four biome files shipped in the core jar without a server. */
public final class CoreDefaultsTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) throws Exception {
        check("fauna.yml", valid("fauna.yml", "fauna", false));
        check("flora.yml", valid("flora.yml", "flora", false));
        check("sprout.yml", valid("sprout.yml", "sprout", false));
        check("decay.yml", valid("decay.yml", "decay", true));

        byte[] broken = "fauna:\n  schema: 21\n  species: [oops\n".getBytes(StandardCharsets.UTF_8);
        check("YAML quebrado", !BiomeConfigValidator.validate(broken, "fauna", false).ok());
        byte[] missing = "fauna:\n  schema: 21\n".getBytes(StandardCharsets.UTF_8);
        check("sem species", !BiomeConfigValidator.validate(missing, "fauna", false).ok());
        byte[] future = "fauna:\n  schema: 999\n  species: {minecraft:pig: {}}\n".getBytes(StandardCharsets.UTF_8);
        check("schema futuro", !BiomeConfigValidator.validate(future, "fauna", false).ok());

        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }

    private static boolean valid(String resource, String root, boolean decay) throws Exception {
        try (InputStream in = CoreDefaultsTest.class.getResourceAsStream("/" + resource)) {
            if (in == null) return false;
            return BiomeConfigValidator.validate(in.readAllBytes(), root, decay).ok();
        }
    }
}
