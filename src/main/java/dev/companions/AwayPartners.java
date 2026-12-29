package dev.companions;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Partners that went to a far place on an order. */
public final class AwayPartners {
    private static final Set<UUID> AWAY = ConcurrentHashMap.newKeySet();

    private AwayPartners() {}

    public static boolean contains(UUID entity) { return AWAY.contains(entity); }

    public static void set(UUID entity, boolean away) {
        if (away) AWAY.add(entity); else AWAY.remove(entity);
    }
}
