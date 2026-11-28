import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Random;

/**
 * Visual warning pulse for a hotspot. The particle changes with the decay
 * stage: pale ash while only signals are up, darker ash once the crack starts,
 * and block crumbs plus spores in ruins. Same reading as an old building
 * turning into dust and moss.
 */
public final class HotspotParticles {
    private static final double RADIUS = 24.0;

    private HotspotParticles() {
    }

    /** Spawns the pulse for one hotspot; returns particles spawned. */
    public static int pulse(World world, Hotspot h, boolean ruined, double level, Random rng) {
        Player nearby = nearestPlayer(world, h, RADIUS);
        if (nearby == null) return 0;
        if (level <= 0.0 && !h.cracked()) return 0;
        int count = 1 + (int) Math.round(level * 4.0);
        if (rng.nextInt(10) < level * 10) count += 3;
        boolean late = h.cracked() || level >= 0.67;
        boolean mid = !late && level >= 0.34;
        Particle base = late ? Particle.ASH : mid ? Particle.ASH : Particle.WHITE_ASH;
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            Block b = pickSolid(world, h, rng);
            if (b == null) break;
            var loc = b.getLocation().add(0.5, 1.0, 0.5);
            if (ruined && rng.nextInt(3) == 0) {
                world.spawnParticle(Particle.SPORE_BLOSSOM_AIR, loc, 2, 0.25, 0.25, 0.25, 0.0);
            } else if (late && rng.nextInt(3) == 0) {
                BlockData data = b.getBlockData();
                world.spawnParticle(Particle.BLOCK_CRUMBLE, loc, 2, 0.25, 0.25, 0.25, 0.0, data);
            } else {
                world.spawnParticle(base, loc, 1, 0.25, 0.25, 0.25, 0.0);
            }
            spawned++;
        }
        return spawned;
    }

    private static Player nearestPlayer(World world, Hotspot h, double radius) {
        double cx = (h.minX + h.maxX) / 2.0 + 0.5;
        double cy = (h.minY + h.maxY) / 2.0 + 0.5;
        double cz = (h.minZ + h.maxZ) / 2.0 + 0.5;
        double limit = radius * radius;
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(new org.bukkit.Location(world, cx, cy, cz)) <= limit) return p;
        }
        return null;
    }

    private static Block pickSolid(World world, Hotspot h, Random rng) {
        int tries = 0;
        while (tries++ < 32) {
            int x = h.minX + rng.nextInt(h.maxX - h.minX + 1);
            int y = h.minY + rng.nextInt(h.maxY - h.minY + 1);
            int z = h.minZ + rng.nextInt(h.maxZ - h.minZ + 1);
            Block b = world.getBlockAt(x, y, z);
            if (b.getType().isSolid() && b.getType() != Material.VINE && b.getType() != Material.COBWEB) return b;
        }
        return null;
    }
}
