package corelinks.henry.hshopplus.dynamic;

import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.shop.StockSettings;
import corelinks.henry.hshopplus.transaction.TransactionType;
import java.util.function.Supplier;

public final class StockService {

    private final MarketStateStore states;
    private final Supplier<DynamicSettings> settings;

    public StockService(MarketStateStore states, Supplier<DynamicSettings> settings) {
        this.states = states;
        this.settings = settings;
    }

    public boolean tracked(ShopItem item) {
        return settings.get().stock().enabled() && item.stock().enabled();
    }

    public long stock(ShopItem item) {
        MarketState state = states.get(item.id());
        return state == null ? 0L : state.stock();
    }

    public boolean canPurchase(ShopItem item, long quantity) {
        if (!tracked(item) || !item.stock().limitPurchases()) {
            return true;
        }
        return stock(item) - quantity >= item.stock().min();
    }

    public MarketState applyTrade(ShopItem item, TransactionType type, int quantity, int impact) {
        long now = System.currentTimeMillis();
        boolean tracked = tracked(item);
        StockSettings stock = item.stock();
        return states.update(item.id(), state -> {
            if (type == TransactionType.BUY) {
                long newStock = tracked ? stock.clamp(state.stock() - impact) : state.stock();
                return state.withPurchase(quantity, impact, newStock, now);
            }
            long newStock = tracked ? stock.clamp(state.stock() + impact) : state.stock();
            return state.withSale(quantity, impact, newStock, now);
        });
    }

    public MarketState setStock(ShopItem item, long amount) {
        return states.update(item.id(), state -> state.withStock(item.stock().clamp(amount)));
    }

    public MarketState addStock(ShopItem item, long delta) {
        return states.update(item.id(), state -> state.withStock(item.stock().clamp(state.stock() + delta)));
    }

    public void ensureStates(Iterable<ShopItem> items) {
        for (ShopItem item : items) {
            MarketState state = states.ensure(item.id(), item.stock().clamp(item.stock().initial()));
            long clamped = item.stock().clamp(state.stock());
            if (clamped != state.stock()) {
                states.update(item.id(), existing -> existing.withStock(clamped));
            }
        }
    }
}
