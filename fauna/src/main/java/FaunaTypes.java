import org.bukkit.entity.EntityType;

import java.util.EnumSet;
import java.util.Set;

/** Animal types the fauna module manages. */
final class FaunaTypes {
    private static final Set<EntityType> MANAGED = EnumSet.of(
            EntityType.PIG, EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.RABBIT,
            EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.HOGLIN);

    private FaunaTypes() {
    }

    static boolean isManaged(EntityType type) {
        return MANAGED.contains(type);
    }
}
