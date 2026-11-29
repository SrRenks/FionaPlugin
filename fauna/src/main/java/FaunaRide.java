import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Horse;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.UUID;
import java.util.function.Consumer;

/** Horse speed and stamina while a player rides. */
final class FaunaRide implements Listener {
    private static final UUID RIDE_UUID = UUID.fromString("6b1e1a51-0000-4000-8000-000000000001");

    record Wiring(FaunaHerd herd, FaunaVitality vitality, Consumer<String> log) {
    }

    private final FaunaHerd herd;
    private final FaunaVitality vitality;
    private final Consumer<String> log;
    private int rideLogTick;

    FaunaRide(Wiring wiring) {
        this.herd = wiring.herd();
        this.vitality = wiring.vitality();
        this.log = wiring.log();
    }

    private void rideTick(LivingEntity mount, double speedFactor) {
        if (!(mount instanceof Horse horse)) return;
        AttributeInstance attr = horse.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attr == null) return;
        double base = 0.225;
        double target = base * speedFactor;
        for (AttributeModifier m : attr.getModifiers()) {
            if (m.getUniqueId().equals(RIDE_UUID)) attr.removeModifier(m);
        }
        double delta = target - base;
        if (Math.abs(delta) > 0.001)
            attr.addModifier(new AttributeModifier(RIDE_UUID, "eco_ride",
                    delta, AttributeModifier.Operation.ADD_NUMBER));
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent e) {
        org.bukkit.entity.Entity vehicle = e.getPlayer().getVehicle();
        if (!(vehicle instanceof Horse horse)) return;
        FaunaAnimal a = herd.animals.computeIfAbsent(horse.getUniqueId(), key -> vitality.newAnimal());
        double dx = e.getTo().getX() - e.getFrom().getX();
        double dz = e.getTo().getZ() - e.getFrom().getZ();
        boolean moving = Math.hypot(dx, dz) > 0.02;
        if (moving) {
            if (a.saturation > 0) a.saturation = Math.max(0, a.saturation - 0.005);
            else a.vigor = Math.max(0.2, a.vigor - 0.002);
        }
        double factor = 0.75 + 0.25 * a.saturation + 0.20 * a.vigor;
        rideTick(horse, factor);
        if (++rideLogTick % 20 == 0 || factor < 0.8)
            log.accept("{\"ev\":\"ride\",\"sat\":" + String.format("%.2f", a.saturation)
                    + ",\"vig\":" + String.format("%.2f", a.vigor)
                    + ",\"factor\":" + String.format("%.2f", factor) + "}");
    }
}
