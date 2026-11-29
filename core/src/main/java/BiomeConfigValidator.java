import org.yaml.snakeyaml.Yaml;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;

/** Validates one biome YAML before BiomeCore builds its tables. */
final class BiomeConfigValidator {
    record Result(boolean ok, String message) {
        static Result pass() { return new Result(true, ""); }
        static Result fail(String message) { return new Result(false, message); }
    }

    private BiomeConfigValidator() {
    }

    static Result validate(byte[] raw, String rootKey, boolean decay) {
        if (raw == null || raw.length == 0) return Result.fail("arquivo vazio");
        Object parsed;
        try {
            parsed = new Yaml().load(new ByteArrayInputStream(raw));
        } catch (Exception ex) {
            return Result.fail("YAML inválido: " + ex.getMessage());
        }
        if (!(parsed instanceof Map<?, ?> root)) return Result.fail("raiz YAML não é um mapa");
        Object section = root.get(rootKey);
        if (!(section instanceof Map<?, ?> body)) return Result.fail("falta a raiz '" + rootKey + "'");
        Object schema = body.get("schema");
        if (schema instanceof Number n && n.intValue() > BiomeCore.SCHEMA) {
            return Result.fail("schema " + n + " acima do suportado (" + BiomeCore.SCHEMA + ")");
        }
        if (decay) {
            if (!(body.get("biomes") instanceof Map<?, ?> biomes) || biomes.isEmpty()) {
                return Result.fail("falta 'biomes'");
            }
            return Result.pass();
        }
        if (!(body.get("species") instanceof Map<?, ?> species) || species.isEmpty()) {
            return Result.fail("falta 'species'");
        }
        for (Map.Entry<?, ?> e : species.entrySet()) {
            if (!(e.getValue() instanceof Map<?, ?> def)) {
                return Result.fail("species '" + e.getKey() + "' não é um mapa");
            }
            Object forbidden = def.get("forbidden");
            if (forbidden != null && !(forbidden instanceof List<?>)) {
                return Result.fail("species '" + e.getKey() + "': 'forbidden' não é lista");
            }
            Object overrides = def.get("overrides");
            if (overrides instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> ov : map.entrySet()) {
                    if (!(ov.getValue() instanceof Number)) {
                        return Result.fail("species '" + e.getKey() + "': override de '"
                                + ov.getKey() + "' não é número");
                    }
                }
            }
        }
        return Result.pass();
    }
}
