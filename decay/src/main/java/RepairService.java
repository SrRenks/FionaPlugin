import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Clay repair: two levels off the worst blocks of the crack first, then the
 * area around the click, then the clicked block. A global cooldown per crack
 * keeps one click from being repeated in the same tick window.
 */
final class RepairService {

    /** Collaborators the service reads. */
    record Wiring(Server server, Map<String, Strain> registered, StructureTracker structures,
                  DecayCounters counters) {
    }

    private final Server server;
    private final Map<String, Strain> registered;
    private final StructureTracker structures;
    private final DecayCounters counters;
    private final LongSupplier clock;
    private final Consumer<String> log;
    private final Map<Integer, Long> cooldown = new HashMap<>();
    private double repairPerClay = 0.2;
    private int levelsPerClay = 2;
    private double levelDamage = 0.1;

    RepairService(Wiring wiring, LongSupplier clock, Consumer<String> log) {
        this.server = wiring.server();
        this.registered = wiring.registered();
        this.structures = wiring.structures();
        this.counters = wiring.counters();
        this.clock = clock;
        this.log = log;
    }

    void configure(double repairPerClay, int levelsPerClay, double levelDamage) {
        this.repairPerClay = repairPerClay;
        this.levelsPerClay = levelsPerClay;
        this.levelDamage = levelDamage;
    }

    /** Clay is the only repair material: right-click a damaged block with clay in hand. */
    void onRepair(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = e.getItem();
        if (hand == null || hand.getType() != Material.CLAY_BALL || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        StructureTracker.Cluster c = structures.at(b.getX(), b.getY(), b.getZ());
        Strain s = registered.get(DecayRegistry.key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ()));
        if (s == null || s.damage <= 0) return;
        long now = clock.getAsLong();
        if (c != null && now < cooldown.getOrDefault(c.id, 0L)) return;
        if (c != null) cooldown.put(c.id, now + 12L);
        int repairedBlocks = repairWorst(c, b);
        if (repairedBlocks == 0) {
            int area = repairArea(c, b);
            if (area == 0) s.damage = Math.max(0, s.damage - repairPerClay);
        }
        if (hand.getAmount() > 1) hand.setAmount(hand.getAmount() - 1);
        else e.getPlayer().getInventory().setItemInMainHand(null);
        b.getWorld().spawnParticle(Particle.TRIAL_SPAWNER_DETECTION,
                b.getLocation().add(0.5, 0.5, 0.5), 6, 0.3, 0.3, 0.3, 0);
        b.getWorld().playSound(b.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
        if (c != null && c.house) Disrepair.cleanOne(b.getWorld(), c);
        if (c != null && crackCleared(c)) {
            b.getWorld().spawnParticle(Particle.TRIAL_SPAWNER_DETECTION_OMINOUS,
                    b.getLocation().add(0.5, 0.5, 0.5), 12, 0.4, 0.4, 0.4, 0);
            b.getWorld().playSound(b.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_HURT, 1.4f, 0.8f);
        }
        counters.repaired++;
        log.accept("Decay repair at " + b.getX() + "," + b.getY() + "," + b.getZ()
                + " damage=" + String.format("%.2f", s.damage));
        e.setCancelled(true);
    }

    /** Spreads the clay over the worst blocks of the crack; returns how many it touched. */
    private int repairWorst(StructureTracker.Cluster c, Block clicked) {
        if (c == null) return 0;
        List<Strain> strains = new ArrayList<>();
        for (Long bk : c.blocks.keySet()) {
            int[] p = HouseClassifier.unkey(bk);
            Strain st = registered.get(DecayRegistry.key(clicked.getWorld().getName(), p[0], p[1], p[2]));
            if (st != null) strains.add(st);
        }
        if (strains.isEmpty()) return 0;
        double[] damage = new double[strains.size()];
        for (int i = 0; i < strains.size(); i++) damage[i] = strains.get(i).damage;
        int[] picks = CrackRepair.worstFirst(damage, levelsPerClay, levelDamage);
        for (int i : picks) strains.get(i).damage = Math.max(0, strains.get(i).damage - levelDamage);
        return picks.length;
    }

    /** After the visible crack is clean, the last clay touches the nearby blocks. */
    private int repairArea(StructureTracker.Cluster c, Block clicked) {
        if (c == null) return 0;
        int touched = 0;
        for (Long bk : c.blocks.keySet()) {
            if (touched >= 8) break;
            int[] p = HouseClassifier.unkey(bk);
            Block target = clicked.getWorld().getBlockAt(p[0], p[1], p[2]);
            if (target.getLocation().distanceSquared(clicked.getLocation()) > 9.0) continue;
            Strain st = registered.get(DecayRegistry.key(clicked.getWorld().getName(), p[0], p[1], p[2]));
            if (st == null || st.damage <= 0) continue;
            st.damage = Math.max(0, st.damage - levelDamage);
            touched++;
        }
        return touched;
    }

    private boolean crackCleared(StructureTracker.Cluster c) {
        String world = server.getWorlds().get(0).getName();
        for (Long bk : c.blocks.keySet()) {
            int[] p = HouseClassifier.unkey(bk);
            Strain st = registered.get(DecayRegistry.key(world, p[0], p[1], p[2]));
            if (st != null && st.damage >= levelDamage) return false;
        }
        return true;
    }
}
