import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Random;
import java.util.function.Consumer;

/** Milk, wool, slaughter drops and hand feeding. */
final class FaunaProducts implements Listener {
    record Wiring(FaunaHerd herd, FaunaVitality vitality, Random rng, Consumer<String> log) {
    }

    private final FaunaHerd herd;
    private final FaunaVitality vitality;
    private final Random rng;
    private final Consumer<String> log;

    FaunaProducts(Wiring wiring) {
        this.herd = wiring.herd();
        this.vitality = wiring.vitality();
        this.rng = wiring.rng();
        this.log = wiring.log();
    }

    @EventHandler
    public void onMilk(PlayerInteractEntityEvent e) {
        if (e.getRightClicked().getType() != org.bukkit.entity.EntityType.COW) return;
        if (e.getPlayer().getInventory().getItemInMainHand().getType() != Material.BUCKET) return;
        FaunaAnimal a = herd.animals.computeIfAbsent(e.getRightClicked().getUniqueId(), key -> vitality.newAnimal());
        if (a.vigor < 0.30) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Weak cow: no milk."));
            log.accept("{\"ev\":\"milk_blocked\",\"vig\":" + String.format("%.2f", a.vigor) + "}");
        }
    }

    @EventHandler
    public void onShear(PlayerShearEntityEvent e) {
        if (e.getEntity().getType() != org.bukkit.entity.EntityType.SHEEP) return;
        FaunaAnimal a = herd.animals.computeIfAbsent(e.getEntity().getUniqueId(), key -> vitality.newAnimal());
        if (a.vigor < 0.30) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Weak sheep: not enough wool."));
            log.accept("{\"ev\":\"shear_blocked\",\"vig\":" + String.format("%.2f", a.vigor) + "}");
            return;
        }
        int extra = (int) Math.floor(a.vigor * 2.0);
        if (extra > 0) {
            e.getEntity().getWorld().dropItemNaturally(e.getEntity().getLocation(),
                    new ItemStack(Material.WHITE_WOOL, extra));
            log.accept("{\"ev\":\"wool_bonus\",\"n\":" + extra + "}");
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (!FaunaTypes.isManaged(e.getEntityType())) return;
        FaunaAnimal a = herd.animals.remove(e.getEntity().getUniqueId());
        if (a == null) return;
        int farmed = (int) Math.round((12 + rng.nextInt(7)) * a.vigor * a.vigor);
        int meat = Math.max(rng.nextInt(3) + 1, farmed);
        if (e.getEntity().getKiller() instanceof Player k) {
            int loot = k.getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.LOOTING);
            if (loot > 0) meat = (int) Math.round(meat * (1.0 + 0.25 * loot));
        }
        e.getDrops().clear();
        Material drop = switch (e.getEntityType()) {
            case COW -> Material.BEEF;
            case SHEEP -> Material.MUTTON;
            case CHICKEN -> Material.CHICKEN;
            case RABBIT -> Material.RABBIT;
            default -> Material.PORKCHOP;
        };
        e.getDrops().add(new ItemStack(drop, meat));
        log.accept("{\"ev\":\"slaughter\",\"fat\":" + a.vigor + ",\"meat\":" + meat + "}");
    }

    @EventHandler
    public void onFeed(PlayerInteractEntityEvent e) {
        if (!FaunaTypes.isManaged(e.getRightClicked().getType())) return;
        ItemStack hand = e.getPlayer().getInventory().getItemInMainHand();
        if (!FaunaFood.accepts(e.getRightClicked().getType(), hand.getType())) return;
        FaunaAnimal a = herd.animals.computeIfAbsent(e.getRightClicked().getUniqueId(), key -> vitality.newAnimal());
        if (a.satiety >= 0.5) {
            e.getPlayer().sendActionBar(Component.text("Not hungry."));
            return;
        }
        // The vanilla interaction consumes the item and sets love; only the
        // Fauna satiety bookkeeping belongs here.
        a.satiety = 1.0;
        log.accept("{\"ev\":\"handfeed\",\"food\":" + 1.0 + "}");
    }
}
