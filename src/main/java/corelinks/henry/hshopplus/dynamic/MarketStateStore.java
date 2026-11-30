package corelinks.henry.hshopplus.dynamic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public final class MarketStateStore {

    private final Map<String, MarketState> states = new ConcurrentHashMap<>();
    private final Set<String> dirty = ConcurrentHashMap.newKeySet();

    public void load(Collection<MarketState> loaded) {
        for (MarketState state : loaded) {
            states.put(state.itemId(), state);
        }
    }

    public MarketState get(String itemId) {
        return states.get(itemId);
    }

    public MarketState ensure(String itemId, long initialStock) {
        MarketState created = states.computeIfAbsent(itemId, id -> {
            dirty.add(id);
            return MarketState.initial(id, initialStock);
        });
        return created;
    }

    public MarketState update(String itemId, UnaryOperator<MarketState> function) {
        MarketState updated = states.computeIfPresent(itemId, (id, state) -> function.apply(state));
        if (updated != null) {
            dirty.add(itemId);
        }
        return updated;
    }

    public List<MarketState> drainDirty() {
        List<MarketState> drained = new ArrayList<>();
        for (String id : List.copyOf(dirty)) {
            dirty.remove(id);
            MarketState state = states.get(id);
            if (state != null) {
                drained.add(state);
            }
        }
        return drained;
    }

    public void markDirty(Collection<MarketState> failed) {
        for (MarketState state : failed) {
            dirty.add(state.itemId());
        }
    }
}
