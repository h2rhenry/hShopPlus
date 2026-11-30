package corelinks.henry.hshopplus.transaction;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TransactionLocks {

    private final Set<UUID> active = ConcurrentHashMap.newKeySet();

    public boolean tryLock(UUID playerId) {
        return active.add(playerId);
    }

    public void unlock(UUID playerId) {
        active.remove(playerId);
    }
}
