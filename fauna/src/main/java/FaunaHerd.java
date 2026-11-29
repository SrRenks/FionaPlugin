import org.bukkit.entity.LivingEntity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

/** Live herd state shared by the fauna services. */
final class FaunaHerd {
    final Map<UUID, FaunaAnimal> animals = new HashMap<>();
    final Set<String> pens = new HashSet<>();
    final Set<String> seeded = new HashSet<>();
    final Map<String, Long> penLastBreed = new HashMap<>();
    final Queue<LivingEntity> catchupQueue = new ArrayDeque<>();
}
