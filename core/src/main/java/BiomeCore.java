import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import org.bukkit.Bukkit;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;

/**
 * Biome core: loads the compact v2.1 config (species first), resolves native
 * breeds from the game tags and derives the float[] matrix with a binary cache.
 */
public final class BiomeCore implements BiomeService {
    public static final int SCHEMA = 21;
    private static final TagKey<Biome> TAG_WARM =
            TagKey.create(RegistryKey.BIOME, "minecraft:spawns_warm_variant_farm_animals");
    private static final TagKey<Biome> TAG_COLD =
            TagKey.create(RegistryKey.BIOME, "minecraft:spawns_cold_variant_farm_animals");
    private static final String[] VARIANTS = {"temperate", "warm", "cold"};

    private final Map<String, Domain> domains = new LinkedHashMap<>();
    private final Map<String, Integer> speciesId = new LinkedHashMap<>();
    private final Map<String, Integer> biomeId = new LinkedHashMap<>();
    private final List<Biome> biomes = new ArrayList<>();
    private final List<String> species = new ArrayList<>();
    private float[] table;   // (biome * species + speciesId) * 3 + variant
    private boolean loaded;
    private String current;
    private java.util.function.Consumer<String> warning = message -> { };

    /** Sets the sink used for one warning per invalid config file. */
    public void setWarningSink(java.util.function.Consumer<String> warning) {
        this.warning = warning;
    }

    private static final class Domain {
        final Map<String, Integer> speciesId = new LinkedHashMap<>();
        final Map<String, Integer> biomeId = new LinkedHashMap<>();
        final List<Biome> biomes = new ArrayList<>();
        final List<String> species = new ArrayList<>();
        float[] table;
    }

    public boolean loaded() { return loaded; }
    public int speciesCount() { return species.size(); }
    public int biomeCount() { return biomes.size(); }

    public int variantId(String v) {
        for (int i = 0; i < VARIANTS.length; i++) if (VARIANTS[i].equals(v)) return i;
        return 0;
    }

    public static String nativeVariant(Biome b) {
        Registry<Biome> reg = Bukkit.getRegistry(Biome.class);
        boolean warm = reg.getTagValues(TAG_WARM).contains(b);
        boolean cold = reg.getTagValues(TAG_COLD).contains(b);
        if (warm && !cold) return "warm";
        if (cold && !warm) return "cold";
        return "temperate";
    }

    private void registerDomain() {
        Domain d = domains.computeIfAbsent(current, k -> new Domain());
        d.speciesId.clear(); d.speciesId.putAll(speciesId);
        d.biomeId.clear(); d.biomeId.putAll(biomeId);
        d.biomes.clear(); d.biomes.addAll(biomes);
        d.species.clear(); d.species.addAll(species);
        d.table = table;
    }

    @Override
    public boolean loaded(String domain) {
        Domain d = domains.get(domain);
        return d != null && d.table != null;
    }

    @Override
    public float aptitude(String domain, Biome biome, String entityKey, String variant) {
        Domain d = domains.get(domain);
        if (d == null) return 1.0f;
        Integer b = d.biomeId.get(biome.getKey().getKey());
        Integer s = d.speciesId.get(entityKey);
        if (b == null || s == null) return 1.0f;
        return d.table[(b * d.species.size() + s) * 3 + variantId(variant)];
    }

    public float aptitude(Biome biome, String entityKey, String variant) {
        Integer b = biomeId.get(biome.getKey().getKey());
        Integer s = speciesId.get(entityKey);
        if (b == null || s == null) return 1.0f;
        return table[(b * species.size() + s) * 3 + variantId(variant)];
    }

    /** Loads the compact YAML; uses the binary cache when the hash matches. */
    @SuppressWarnings("unchecked")
    public boolean load(String domain, File yml, File cache, String rootKey, boolean withVariants) {
        current = domain;
        return load0(yml, cache, rootKey, withVariants);
    }

    private boolean load0(File yml, File cache, String rootKey, boolean withVariants) {
        if (!yml.isFile()) return false;
        biomes.clear();
        biomeId.clear();
        species.clear();
        speciesId.clear();
        table = null;
        loaded = false;
        try {
            byte[] raw = Files.readAllBytes(yml.toPath());
            BiomeConfigValidator.Result check = BiomeConfigValidator.validate(raw, rootKey, false);
            if (!check.ok()) {
                warning.accept(yml.getName() + ": " + check.message());
                return false;
            }
            String hash = sha256(raw);
            if (cache.isFile() && readCache(cache, hash)) { loaded = true; registerDomain(); return true; }
            Map<String, Object> root = new Yaml().load(new ByteArrayInputStream(raw));
            Map<String, Object> fauna = (Map<String, Object>) root.get(rootKey);
            if (fauna == null) return false;
            Object schema = fauna.get("schema");
            if (schema instanceof Number n && n.intValue() > SCHEMA) return false;
            Map<String, Object> sp = (Map<String, Object>) fauna.get("species");
            if (sp == null) return false;

            Registry<Biome> reg = Bukkit.getRegistry(Biome.class);
            for (Biome b : reg) {
                biomeId.put(b.getKey().getKey(), biomes.size());
                biomes.add(b);
            }
            for (String key : sp.keySet()) {
                speciesId.put(key, species.size());
                species.add(key);
            }
            table = new float[biomes.size() * species.size() * 3];
            for (Map.Entry<String, Object> e : sp.entrySet()) {
                Map<String, Object> def = (Map<String, Object>) e.getValue();
                Set<String> forbidden = new HashSet<>();
                Object f = def.get("forbidden");
                if (f instanceof List<?> list) for (Object o : list) forbidden.add(String.valueOf(o));
                Map<String, Double> overrides = new HashMap<>();
                Object ov = def.get("overrides");
                if (ov instanceof Map<?, ?> m)
                    for (Map.Entry<?, ?> me : m.entrySet())
                        if (me.getValue() instanceof Number num) overrides.put(String.valueOf(me.getKey()), num.doubleValue());
                int s = speciesId.get(e.getKey());
                for (int b = 0; b < biomes.size(); b++) {
                    String key = biomes.get(b).getKey().getKey();
                    boolean forb = forbidden.contains(key);
                    double base = overrides.getOrDefault(key, 1.0);
                    if (!withVariants) {
                        float value = forb ? 0.0f : (float) base;
                        for (int v = 0; v < 3; v++) table[(b * species.size() + s) * 3 + v] = value;
                    } else {
                        String nativeV = nativeVariant(biomes.get(b));
                        for (int v = 0; v < 3; v++) {
                            String variant = VARIANTS[v];
                            float value;
                            if (variant.equals(nativeV)) value = forb ? 1.0f : (float) base;
                            else if (adjacent(variant, nativeV)) value = forb ? 0.0f : (float) (0.6 * base);
                            else value = 0.0f;
                            table[(b * species.size() + s) * 3 + v] = value;
                        }
                    }
                }
            }
            writeCache(cache, hash);
            loaded = true;
            registerDomain();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private float[] decayTable;   // (biome * 4) + material

    /** Carrega decay.yml: biome -> { wood, metal, organic, stone }. */
    @SuppressWarnings("unchecked")
    public boolean loadDecay(File yml) {
        if (!yml.isFile()) return false;
        try {
            byte[] raw = Files.readAllBytes(yml.toPath());
            BiomeConfigValidator.Result check = BiomeConfigValidator.validate(raw, "decay", true);
            if (!check.ok()) {
                warning.accept(yml.getName() + ": " + check.message());
                return false;
            }
            Map<String, Object> root = new Yaml().load(new ByteArrayInputStream(raw));
            Map<String, Object> decay = (Map<String, Object>) root.get("decay");
            if (decay == null) return false;
            Object schema = decay.get("schema");
            if (schema instanceof Number n && n.intValue() > SCHEMA) return false;
            Map<String, Object> biomesMap = (Map<String, Object>) decay.get("biomes");
            if (biomesMap == null) return false;
            Registry<Biome> reg = Bukkit.getRegistry(Biome.class);
            decayTable = new float[reg.size() * 4];
            for (int i = 0; i < decayTable.length; i++) decayTable[i] = 1.0f;
            int idx = 0;
            for (Biome b : reg) {
                Map<String, Object> rates = (Map<String, Object>) biomesMap.get("minecraft:" + b.getKey().getKey());
                if (rates == null) rates = (Map<String, Object>) biomesMap.get(b.getKey().getKey());
                if (rates != null) {
                    decayTable[idx * 4] = f(rates.get("wood"));
                    decayTable[idx * 4 + 1] = f(rates.get("metal"));
                    decayTable[idx * 4 + 2] = f(rates.get("organic"));
                    decayTable[idx * 4 + 3] = f(rates.get("stone"));
                }
                idx++;
            }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static float f(Object o) { return o instanceof Number n ? n.floatValue() : 1.0f; }

    public boolean hasDecay() { return decayTable != null; }

    /** material: 0 wood, 1 metal, 2 organic, 3 stone. */
    @Override
    public float decay(Biome biome, int material) {
        if (decayTable == null) return 1.0f;
        Registry<Biome> reg = Bukkit.getRegistry(Biome.class);
        int idx = 0;
        for (Biome b : reg) {
            if (b.equals(biome)) return decayTable[idx * 4 + Math.max(0, Math.min(3, material))];
            idx++;
        }
        return 1.0f;
    }

    private static boolean adjacent(String a, String b) {
        if (a.equals(b)) return false;
        if (a.equals("temperate") || b.equals("temperate")) return true;
        return false; // warm x cold = oposto
    }

    private static String sha256(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (byte x : md.digest(data)) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    private boolean readCache(File cache, String hash) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(cache)))) {
            CacheCodec.ReadResult result = CacheCodec.readResult(in, SCHEMA, hash);
            if (result == null) return false;
            Registry<Biome> reg = Bukkit.getRegistry(Biome.class);
            if (result.biomes() != reg.size()) return false;
            this.table = result.table();
            for (Biome b : reg) { biomes.add(b); biomeId.put(b.getKey().getKey(), biomes.size() - 1); }
            for (String key : result.species()) { species.add(key); speciesId.put(key, species.size() - 1); }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private void writeCache(File cache, String hash) {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(cache)))) {
            CacheCodec.write(out, SCHEMA, hash, biomes.size(), species.size(), table, species);
        } catch (Exception ignored) {}
    }

}
