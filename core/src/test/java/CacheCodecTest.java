import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.List;

public final class CacheCodecTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean got, boolean want) {
        boolean ok = got == want;
        System.out.printf("%s %s = %s (esperado %s)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        float[] table = {1f, 0.6f, 0f, 0.5f, 1f, 0.2f};
        CacheCodec.write(out, 21, "abc123", 1, 2, table, List.of("minecraft:pig", "minecraft:cow"));
        byte[] raw = bytes.toByteArray();
        float[] back = CacheCodec.read(new DataInputStream(new ByteArrayInputStream(raw)), 21, "abc123");
        check("round-trip devolve tabela", back != null, true);
        check("valores batem", back != null && back[1] == 0.6f && back[4] == 1f, true);
        check("hash errado rejeita", CacheCodec.read(
                new DataInputStream(new ByteArrayInputStream(raw)), 21, "zzz") == null, true);
        check("schema errado rejeita", CacheCodec.read(
                new DataInputStream(new ByteArrayInputStream(raw)), 22, "abc123") == null, true);
        var full = CacheCodec.readResult(new DataInputStream(new ByteArrayInputStream(raw)), 21, "abc123");
        check("readResult devolve species", full != null && full.species().equals(List.of("minecraft:pig", "minecraft:cow")), true);
        check("readResult devolve biomes", full != null && full.biomes() == 1, true);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
