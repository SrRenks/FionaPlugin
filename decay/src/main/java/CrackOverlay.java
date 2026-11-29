import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Client-side crack overlay, refreshed every second. House blocks read their
 * debt as progress; a cracked hotspot renders the tessellated network on the
 * mid-Z plane. One source id per block keeps independent overlays apart.
 */
final class CrackOverlay {

    /** Collaborators the overlay reads but does not own. */
    record Wiring(Server server, Map<String, Strain> registered, StructureTracker structures,
                  HotspotService hotspots, DecayCounters counters) {
    }

    private static final int MAX_SENT = 200;
    private static final double REACH_SQUARED = 4096;

    private final Server server;
    private final Map<String, Strain> registered;
    private final StructureTracker structures;
    private final HotspotService hotspots;
    private final DecayCounters counters;
    private final BooleanSupplier houseDetection;

    CrackOverlay(Wiring wiring, BooleanSupplier houseDetection) {
        this.server = wiring.server();
        this.registered = wiring.registered();
        this.structures = wiring.structures();
        this.hotspots = wiring.hotspots();
        this.counters = wiring.counters();
        this.houseDetection = houseDetection;
    }

    void render() {
        renderDebt();
        renderNetwork();
    }

    /** Damaged house blocks show their stored debt as progress. */
    private void renderDebt() {
        int sent = 0;
        for (Map.Entry<String, Strain> e : registered.entrySet()) {
            Strain s = e.getValue();
            if (s.damage < 0.05 || sent > MAX_SENT) continue;
            if (!houseDetection.getAsBoolean() || !houseAt(s.world, s.x, s.y, s.z)) continue;
            World w = server.getWorld(s.world);
            if (w == null || w.getPlayers().isEmpty()) continue;
            Block b = w.getBlockAt(s.x, s.y, s.z);
            float progress = (float) Math.min(0.9, Math.max(0.1, CrackLevels.level(s.damage) / 10.0));
            for (Player p : w.getPlayers()) {
                if (p.getLocation().distanceSquared(b.getLocation()) > REACH_SQUARED) continue;
                p.sendBlockDamage(b.getLocation(), progress, 1_000_000 + s.x * 131 + s.y * 17 + s.z * 7);
                sent++;
                counters.cracksSent++;
            }
        }
    }

    /** A cracked hotspot shows the network level per cell on the mid-Z plane. */
    private void renderNetwork() {
        for (Hotspot h : hotspots.all()) {
            if (!h.cracked()) continue;
            World w = server.getWorld(h.world);
            if (w == null || w.getPlayers().isEmpty()) continue;
            int z = (h.minZ + h.maxZ) / 2;
            for (CrackNetwork.Cell cell : h.network) {
                Block b = w.getBlockAt(h.minX + cell.x(), h.minY + cell.y(), z);
                if (b.getType() == Material.AIR) continue;
                float progress = (float) Math.min(0.9, cell.level() / 10.0);
                for (Player p : w.getPlayers()) {
                    if (p.getLocation().distanceSquared(b.getLocation()) > REACH_SQUARED) continue;
                    p.sendBlockDamage(b.getLocation(), progress,
                            2_000_000 + h.clusterId * 71 + cell.x() * 13 + cell.y());
                    counters.cracksSent++;
                }
            }
        }
    }

    private boolean houseAt(String world, int x, int y, int z) {
        StructureTracker.Cluster c = structures.at(world, x, y, z);
        return c != null && (c.house || c.wasHouse);
    }
}
