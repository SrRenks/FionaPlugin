/** Chooses which cracked blocks a clay ball repairs: worst levels first. */
public final class CrackRepair {
    private CrackRepair() {
    }

    /**
     * Returns the indexes to reduce, highest damage first. Each index appears at
     * most once and only while its damage is at least one level.
     */
    public static int[] worstFirst(double[] damage, int doses, double levelDamage) {
        int[] picked = new int[Math.max(0, doses)];
        int count = 0;
        boolean[] used = new boolean[damage.length];
        while (count < picked.length) {
            int best = -1;
            for (int i = 0; i < damage.length; i++) {
                if (used[i] || damage[i] < levelDamage) continue;
                if (best < 0 || damage[i] > damage[best]) best = i;
            }
            if (best < 0) break;
            used[best] = true;
            picked[count++] = best;
        }
        if (count == picked.length) return picked;
        int[] out = new int[count];
        System.arraycopy(picked, 0, out, 0, count);
        return out;
    }
}
