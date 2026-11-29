import java.util.UUID;

/** Pure tests for the per-day breeding caps. */
public final class FaunaLimitsTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        UUID a = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID b = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID c = UUID.fromString("00000000-0000-0000-0000-000000000003");

        FaunaLimits pair = new FaunaLimits(1, 4);
        pair.prune(1);
        check("par livre", pair.allowPair(a, b));
        pair.recordPair(a, b);
        check("par no cap", !pair.allowPair(a, b));
        check("par invertido conta igual", !pair.allowPair(b, a));
        check("outro par livre", pair.allowPair(a, c));
        pair.recordPair(b, a);
        check("segundo par independente", pair.allowPair(a, c));

        FaunaLimits chunk = new FaunaLimits(1, 2);
        chunk.prune(1);
        check("chunk livre 1", chunk.allowChunk("world", 10, 10));
        chunk.recordChunk("world", 10, 10);
        check("chunk livre 2", chunk.allowChunk("world", 10, 10));
        chunk.recordChunk("world", 10, 10);
        check("chunk no cap", !chunk.allowChunk("world", 10, 10));
        check("outro chunk livre", chunk.allowChunk("world", 200, 10));
        check("mesmo chunk em outro mundo", chunk.allowChunk("world_nether", 10, 10));

        chunk.prune(2);
        check("prune limpa o dia", chunk.allowChunk("world", 10, 10));

        FaunaLimits off = new FaunaLimits(0, 0);
        for (int i = 0; i < 5; i++) off.recordPair(a, b);
        check("cap zero desliga", off.allowPair(a, b));
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
