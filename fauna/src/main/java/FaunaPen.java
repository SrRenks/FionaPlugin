import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.function.Consumer;

/** Composter pens: registration, fill counters and the bone-meal guard. */
final class FaunaPen implements Listener {
    record Wiring(JavaPlugin plugin, FaunaHerd herd, FaunaClock clock, FaunaCounters counters,
                  Consumer<String> log) {
    }

    private final JavaPlugin plugin;
    private final FaunaHerd herd;
    private final FaunaClock clock;
    private final FaunaCounters counters;
    private final Consumer<String> log;

    FaunaPen(Wiring wiring) {
        this.plugin = wiring.plugin();
        this.herd = wiring.herd();
        this.clock = wiring.clock();
        this.counters = wiring.counters();
        this.log = wiring.log();
    }

    @EventHandler
    public void onPen(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null || e.getClickedBlock().getType() != Material.COMPOSTER) return;
        String key = FaunaPositions.locKey(e.getClickedBlock().getLocation());
        if (herd.pens.add(key)) {
            herd.penLastBreed.putIfAbsent(key, clock.nowDay());
            log.accept("{\"ev\":\"pen\",\"at\":\"" + key + "\"}");
        }
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK
                && e.getItem() != null && e.getItem().getType() == Material.WHEAT
                && e.getClickedBlock().getBlockData() instanceof Levelled before) {
            int lv = before.getLevel();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                Block b2 = e.getClickedBlock();
                if (b2.getBlockData() instanceof Levelled after) {
                    if (after.getLevel() > lv) counters.fillOk++; else counters.fillFail++;
                }
            });
        }
        // level 7 + any compostable = would turn into bone meal and empty the stock
        if (e.getClickedBlock().getBlockData() instanceof Levelled c && c.getLevel() >= 7
                && e.getItem() != null && e.getItem().getType() != Material.AIR) {
            e.setCancelled(true);
            log.accept("{\"ev\":\"bonemeal_blocked\"}");
        }
    }

    @EventHandler
    public void onBreakPen(BlockBreakEvent e) {
        if (e.getBlock().getType() != Material.COMPOSTER) return;
        if (!herd.pens.contains(FaunaPositions.locKey(e.getBlock().getLocation()))) return;
        if (e.getBlock().getBlockData() instanceof Levelled c && c.getLevel() > 0)
            e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.5, 0.5),
                    new ItemStack(Material.WHEAT, c.getLevel()));
        herd.pens.remove(FaunaPositions.locKey(e.getBlock().getLocation()));
    }
}
