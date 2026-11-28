/** Pure tests for the structure profile classifier. */
public final class StructureProfileTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean got, boolean want) {
        boolean ok = got == want;
        System.out.printf("%s %s = %s (esperado %s)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    static StructureProfile.Vars v(int volume, int bbox, int interior, double roof,
                                  int utility, int redstone, int deco) {
        return new StructureProfile.Vars(volume, bbox, interior, roof, utility, redstone, deco);
    }

    public static void main(String[] args) {
        check("torre de 3 blocos e lixo",
                StructureProfile.classify(v(3, 3, 0, 0, 0, 0, 0)) == StructureProfile.Kind.JUNK, true);
        check("casa fechada com cama e bau",
                StructureProfile.classify(v(40, 80, 20, 1.0, 3, 0, 0)) == StructureProfile.Kind.HOUSE, true);
        check("casa aberta com patio e utilidade",
                StructureProfile.classify(v(60, 200, 40, 0.2, 2, 0, 2)) == StructureProfile.Kind.HOUSE, true);
        check("monumento grande e decorado sem utilidade",
                StructureProfile.classify(v(200, 600, 0, 0, 0, 0, 10)) == StructureProfile.Kind.MONUMENT, true);
        check("monumento alto nao denso",
                StructureProfile.classify(v(120, 900, 0, 0, 0, 0, 6)) == StructureProfile.Kind.MONUMENT, true);
        check("cerca pequena e decoracao",
                StructureProfile.classify(v(16, 40, 0, 0, 0, 0, 0)) == StructureProfile.Kind.DECORATION, true);
        check("redstone tem prioridade",
                StructureProfile.classify(v(40, 80, 20, 1.0, 3, 2, 0)) == StructureProfile.Kind.REDSTONE, true);
        check("multiplicador de lixo", StructureProfile.multiplier(StructureProfile.Kind.JUNK) == 2.0, true);
        check("multiplicador de monumento", StructureProfile.multiplier(StructureProfile.Kind.MONUMENT) == 0.05, true);
        check("redstone nao decai", StructureProfile.multiplier(StructureProfile.Kind.REDSTONE) == 0.0, true);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
