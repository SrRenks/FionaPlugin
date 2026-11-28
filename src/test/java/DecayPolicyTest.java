/** Pure tests for the decay policy. */
public final class DecayPolicyTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean got, boolean want) {
        boolean ok = got == want;
        System.out.printf("%s %s = %s (esperado %s)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] args) {
        check("piston e redstone", DecayPolicy.isRedstone("PISTON"), true);
        check("repeater e redstone", DecayPolicy.isRedstone("REPEATER"), true);
        check("botao e redstone", DecayPolicy.isRedstone("OAK_BUTTON"), true);
        check("trilho e redstone", DecayPolicy.isRedstone("RAIL"), true);
        check("planks nao e redstone", DecayPolicy.isRedstone("OAK_PLANKS"), false);
        check("pedra nao e redstone", DecayPolicy.isRedstone("STONE"), false);
        check("casa -> estrutural", DecayPolicy.classify(true, false, "cosmetic") == DecayPolicy.Kind.STRUCTURAL, true);
        check("redstone -> none", DecayPolicy.classify(false, true, "cosmetic") == DecayPolicy.Kind.NONE, true);
        check("decoracao cosmetic", DecayPolicy.classify(false, false, "cosmetic") == DecayPolicy.Kind.COSMETIC, true);
        check("decoracao none", DecayPolicy.classify(false, false, "none") == DecayPolicy.Kind.NONE, true);
        check("decoracao normal", DecayPolicy.classify(false, false, "normal") == DecayPolicy.Kind.STRUCTURAL, true);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
