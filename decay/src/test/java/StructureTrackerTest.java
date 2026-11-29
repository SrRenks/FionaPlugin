/** Pure union-find tests; no Bukkit. */
public final class StructureTrackerTest {
    static int pass = 0, fail = 0;

    static void check(String label, int got, int want) {
        boolean ok = got == want;
        System.out.printf("%s %s = %d (esperado %d)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        StructureTracker t = new StructureTracker();
        t.add("world", 0, 0, 0); t.add("world", 1, 0, 0); t.add("world", 2, 0, 0);
        check("linha 3 vira 1 cluster", t.clusterCount(), 1);
        t.add("world", 10, 0, 0);
        check("bloco isolado vira 2 clusters", t.clusterCount(), 2);
        for (int x = 9; x >= 3; x--) t.add("world", x, 0, 0);
        check("ponte conecta os dois", t.clusterCount(), 1);
        StructureTracker.Cluster c = t.at("world", 0, 0, 0);
        check("cluster world", "world".equals(c.world) ? 1 : 0, 1);
        check("tamanho do cluster", c.volume(), 11);
        check("bbox minX", c.minX, 0);
        check("bbox maxX", c.maxX, 10);
        t.remove("world", 20, 0, 0);
        check("remover posicao inexistente nao altera", t.at("world", 0, 0, 0).volume(), 11);
        t.remove("world", 1, 0, 0);
        check("remover bloco do meio", t.at("world", 0, 0, 0).volume(), 10);
        StructureTracker.Cluster meio = t.at("world", 0, 0, 0);
        check("mesmo cluster apos remocao", meio == t.at("world", 2, 0, 0) ? 1 : 0, 1);
        StructureTracker multi = new StructureTracker();
        multi.add("world", 0, 0, 0);
        multi.add("world_nether", 0, 0, 0);
        check("mesma coordenada em dois mundos", multi.clusterCount(), 2);
        multi.remove("world", 0, 0, 0);
        check("remover um mundo preserva o outro", multi.at("world_nether", 0, 0, 0) == null ? 0 : 1, 1);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
