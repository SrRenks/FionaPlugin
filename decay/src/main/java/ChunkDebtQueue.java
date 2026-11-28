import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads a few chunks with tracked blocks, settles their debt through the sweep
 * engine and unloads them. The budget bounds how many chunks one sweep may
 * touch, so an unloaded base pays its backlog over several sweeps.
 */
public final class ChunkDebtQueue {
    private final Server server;
    private final Map<String, Strain> registered;
    private final SweepEngine engine;
    private int budget = 4;
    private int cursor;

    ChunkDebtQueue(Server server, Map<String, Strain> registered, SweepEngine engine) {
        this.server = server;
        this.registered = registered;
        this.engine = engine;
    }

    /** Config: chunks one sweep may load; a negative value becomes zero. */
    void configure(int chunksPerSweep) {
        budget = Math.max(0, chunksPerSweep);
    }

    void process(long now) {
        if (budget <= 0) return;
        Map<String, List<String>> byChunk = new LinkedHashMap<>();
        for (Map.Entry<String, Strain> e : registered.entrySet()) {
            Strain s = e.getValue();
            String ck = s.world + ':' + (s.x >> 4) + ':' + (s.z >> 4);
            byChunk.computeIfAbsent(ck, x -> new ArrayList<>()).add(e.getKey());
        }
        List<String> chunks = new ArrayList<>(byChunk.keySet());
        int n = chunks.size();
        int start = n == 0 ? 0 : Math.floorMod(cursor, n);
        int left = budget;
        for (int i = 0; i < n && left > 0; i++) {
            int index = (start + i) % n;
            String[] parts = chunks.get(index).split(":");
            World w = server.getWorld(parts[0]);
            if (w == null) continue;
            int cx = Integer.parseInt(parts[1]), cz = Integer.parseInt(parts[2]);
            if (w.isChunkLoaded(cx, cz) || playersIn(w, cx, cz)) continue;
            w.getChunkAt(cx, cz);
            for (String k : byChunk.get(chunks.get(index))) {
                Strain s = registered.get(k);
                if (s == null) continue;
                Block b = w.getBlockAt(s.x, s.y, s.z);
                if (b.getType() != s.material) { registered.remove(k); continue; }
                engine.settle(k, s, b, now);
            }
            w.unloadChunk(cx, cz, false);
            left--;
            cursor = (index + 1) % n;
        }
    }

    public static boolean playersIn(World world, int chunkX, int chunkZ) {
        for (Player player : world.getPlayers()) {
            if ((player.getLocation().getBlockX() >> 4) == chunkX
                    && (player.getLocation().getBlockZ() >> 4) == chunkZ) return true;
        }
        return false;
    }
}
