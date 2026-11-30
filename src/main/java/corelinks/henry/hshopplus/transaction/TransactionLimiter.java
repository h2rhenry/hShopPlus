package corelinks.henry.hshopplus.transaction;

import corelinks.henry.hshopplus.config.PluginSettings.LimitSettings;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class TransactionLimiter {

    private final Supplier<LimitSettings> settings;
    private final Map<UUID, Deque<Long>> rates = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Deque<long[]>>> impacts = new ConcurrentHashMap<>();

    public TransactionLimiter(Supplier<LimitSettings> settings) {
        this.settings = settings;
    }

    public boolean tryAcquire(UUID playerId) {
        Deque<Long> window = rates.computeIfAbsent(playerId, id -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > TimeUnit.MINUTES.toMillis(1)) {
                window.pollFirst();
            }
            if (window.size() >= settings.get().maxTransactionsPerMinute()) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }

    public int allowedImpact(UUID playerId, String itemId, int quantity) {
        int cap = settings.get().maxImpactPerItem();
        if (cap <= 0) {
            return quantity;
        }
        return Math.max(0, Math.min(quantity, cap - used(playerId, itemId)));
    }

    public void recordImpact(UUID playerId, String itemId, int impact) {
        if (impact <= 0) {
            return;
        }
        Deque<long[]> window = impacts.computeIfAbsent(playerId, id -> new ConcurrentHashMap<>())
                .computeIfAbsent(itemId, id -> new ArrayDeque<>());
        synchronized (window) {
            window.addLast(new long[]{System.currentTimeMillis(), impact});
        }
    }

    public boolean isAbnormal(int quantity) {
        return quantity >= settings.get().abnormalThreshold();
    }

    public void forget(UUID playerId) {
        rates.remove(playerId);
        impacts.remove(playerId);
    }

    private int used(UUID playerId, String itemId) {
        Map<String, Deque<long[]>> perItem = impacts.getOrDefault(playerId, new HashMap<>());
        Deque<long[]> window = perItem.get(itemId);
        if (window == null) {
            return 0;
        }
        long cutoff = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(settings.get().impactWindowMinutes());
        long total = 0;
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst()[0] < cutoff) {
                window.pollFirst();
            }
            for (long[] entry : window) {
                total += entry[1];
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }
}
