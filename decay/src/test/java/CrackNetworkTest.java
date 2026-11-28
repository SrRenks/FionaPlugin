import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pure test of the deterministic tessellated network. */
public final class CrackNetworkTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        List<CrackNetwork.Cell> a = CrackNetwork.build(21, 13, 7, 3);
        List<CrackNetwork.Cell> b = CrackNetwork.build(21, 13, 7, 3);
        check("deterministico", a.equals(b));
        check("tem caminho", a.size() >= 10);
        boolean bounds = true, connected = true, levels = true;
        Set<Long> cells = new HashSet<>();
        for (CrackNetwork.Cell c : a) {
            if (c.x() < 0 || c.x() >= 21 || c.y() < 0 || c.y() >= 13) bounds = false;
            if (c.level() < 1 || c.level() > 10) levels = false;
            cells.add(((long) c.x() << 32) | (c.y() & 0xffffffffL));
        }
        for (CrackNetwork.Cell c : a) {
            boolean near = cells.contains(((long) (c.x() + 1) << 32) | (c.y() & 0xffffffffL))
                    || cells.contains(((long) (c.x() - 1) << 32) | (c.y() & 0xffffffffL))
                    || cells.contains(((long) c.x() << 32) | ((c.y() + 1) & 0xffffffffL))
                    || cells.contains(((long) c.x() << 32) | ((c.y() - 1) & 0xffffffffL));
            if (!near) connected = false;
        }
        check("dentro dos limites", bounds);
        check("niveis 1..10", levels);
        check("sem bloco isolado", connected);
        check("semente muda o caminho", !CrackNetwork.build(21, 13, 8, 3).equals(a));
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
