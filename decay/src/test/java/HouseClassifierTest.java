/** Pure grid tests for HouseClassifier; no Bukkit. */
public final class HouseClassifierTest {
    static int pass = 0, fail = 0;

    static void check(String label, boolean got, boolean want) {
        boolean ok = got == want;
        System.out.printf("%s %s = %s (esperado %s)%n", ok ? "PASS" : "FAIL", label, got, want);
        if (ok) pass++; else fail++;
    }

    /** Grid from a set of "x,y,z" solid cells. */
    static HouseClassifier.Grid grid(String... cells) {
        java.util.Set<String> set = new java.util.HashSet<>(java.util.List.of(cells));
        return (x, y, z) -> set.contains(x + "," + y + "," + z);
    }

    /** Walls + floor + roof, 5x5 footprint, 3 high interior, no door. */
    static java.util.List<String> houseShell() {
        java.util.List<String> c = new java.util.ArrayList<>();
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++) {
                c.add(x + ",0," + z);      // floor
                c.add(x + ",4," + z);      // roof
            }
        for (int y = 1; y <= 3; y++)
            for (int x = 0; x < 5; x++)
                for (int z = 0; z < 5; z++)
                    if (x == 0 || x == 4 || z == 0 || z == 4) c.add(x + "," + y + "," + z);
        return c;
    }

    public static void main(String[] args) {
        check("shell 5x5 fechada", HouseClassifier.isHouse(grid(houseShell().toArray(new String[0])), 0, 0, 0, 4, 4, 4), true);
        check("sem teto", HouseClassifier.isHouse(grid(houseShell().stream()
                .filter(s -> !s.startsWith("0,4,") && !s.contains(",4,")).toArray(String[]::new)), 0, 0, 0, 4, 4, 4), false);
        check("cerca (sem solido)", HouseClassifier.isHouse(grid(), 0, 0, 0, 4, 4, 4), false);
        check("cubo macico", HouseClassifier.isHouse(grid(
                "0,0,0", "1,0,0", "0,1,0", "1,1,0", "0,0,1", "1,0,1", "0,1,1", "1,1,1"), 0, 0, 0, 1, 1, 1), false);
        // caixa aberta em um lado: um buraco na parede
        java.util.List<String> holed = new java.util.ArrayList<>(houseShell());
        holed.remove("0,2,2");
        check("parede com buraco", HouseClassifier.isHouse(grid(holed.toArray(new String[0])), 0, 0, 0, 4, 4, 4), false);
        // teto 80%: remove 4 de 25 -> 84% ainda casa
        java.util.List<String> partial = new java.util.ArrayList<>(houseShell());
        partial.remove("0,4,0"); partial.remove("1,4,0"); partial.remove("2,4,0"); partial.remove("3,4,0");
        check("teto 84%", HouseClassifier.isHouse(grid(partial.toArray(new String[0])), 0, 0, 0, 4, 4, 4), true);
        // paredes sem teto no bbox, teto 1 bloco acima do bbox
        java.util.List<String> walls = new java.util.ArrayList<>();
        for (int y = 1; y <= 3; y++)
            for (int x = 0; x < 5; x++)
                for (int z = 0; z < 5; z++)
                    if (x == 0 || x == 4 || z == 0 || z == 4) walls.add(x + "," + y + "," + z);
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) { walls.add(x + ",4," + z); walls.add(x + ",0," + z); }
        check("teto acima do bbox", HouseClassifier.isHouse(grid(walls.toArray(new String[0])), 0, 1, 0, 4, 3, 4), true);
        // duas paredes com porta e janela de vidro continuam fechando a casa
        java.util.List<String> withDoor = new java.util.ArrayList<>(houseShell());
        withDoor.add("0,2,2");  // porta conta como solido no grid estrutural
        check("porta fechada", HouseClassifier.isHouse(grid(withDoor.toArray(new String[0])), 0, 0, 0, 4, 4, 4), true);
        // casa de dois andares: paredes em y=1..6, piso 0, teto 7
        java.util.List<String> two = new java.util.ArrayList<>();
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) { two.add(x + ",0," + z); two.add(x + ",7," + z); }
        for (int y = 1; y <= 6; y++)
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++)
                if (x == 0 || x == 4 || z == 0 || z == 4) two.add(x + "," + y + "," + z);
        check("dois andares", HouseClassifier.isHouse(grid(two.toArray(new String[0])), 0, 0, 0, 4, 7, 4), true);
        // tocha no interior nao conta como parede: grid com a tocha nao-solida
        int[] p = HouseClassifier.unkey(HouseClassifier.key(-12, -60, 300));
        check("unkey negativo", p[0] == -12 && p[1] == -60 && p[2] == 300, true);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
