package corelinks.henry.hshopplus.admin;

import corelinks.henry.hshopplus.dynamic.MarketState;
import corelinks.henry.hshopplus.dynamic.MarketStateStore;
import corelinks.henry.hshopplus.dynamic.StockService;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.transaction.AuditLog;
import corelinks.henry.hshopplus.transaction.TransactionJournal;
import corelinks.henry.hshopplus.transaction.TransactionRecord;
import corelinks.henry.hshopplus.transaction.TransactionSource;
import corelinks.henry.hshopplus.transaction.TransactionType;
import java.util.Optional;
import java.util.UUID;

public final class AdminOperations {

    private final MarketStateStore states;
    private final StockService stock;
    private final TransactionJournal journal;
    private final AuditLog audit;

    public AdminOperations(MarketStateStore states, StockService stock, TransactionJournal journal, AuditLog audit) {
        this.states = states;
        this.stock = stock;
        this.journal = journal;
        this.audit = audit;
    }

    public Optional<MarketState> setStock(UUID actor, String actorName, ShopItem item, long amount) {
        MarketState before = states.get(item.id());
        if (before == null || !stock.tracked(item)) {
            return Optional.empty();
        }
        MarketState after = stock.setStock(item, amount);
        recordStock(actor, actorName, item, after.stock() - before.stock(), "set to " + after.stock());
        return Optional.of(after);
    }

    public Optional<MarketState> addStock(UUID actor, String actorName, ShopItem item, long delta) {
        MarketState before = states.get(item.id());
        if (before == null || !stock.tracked(item)) {
            return Optional.empty();
        }
        MarketState after = stock.addStock(item, delta);
        recordStock(actor, actorName, item, after.stock() - before.stock(), "adjusted by " + delta);
        return Optional.of(after);
    }

    public Optional<MarketState> setPrice(UUID actor, String actorName, ShopItem item, double price) {
        if (!item.buyable() || !(price > 0.0) || !Double.isFinite(price)) {
            return Optional.empty();
        }
        double sellOverride = item.sellable() ? price * item.baseSell() / item.baseBuy() : Double.NaN;
        MarketState after = states.update(item.id(), state -> state.withOverrides(price, sellOverride).withCalculation(0.0, 1.0));
        if (after == null) {
            return Optional.empty();
        }
        journal.recordCompleted(record(actor, item, TransactionType.ADMIN_PRICE, 0, price));
        audit.log("ADMIN", actorName + " set base buy price of " + item.id() + " to " + price);
        return Optional.of(after);
    }

    public Optional<MarketState> resetItem(UUID actor, String actorName, ShopItem item) {
        MarketState after = states.update(item.id(), state -> state.reset(item.stock().clamp(item.stock().initial())));
        if (after == null) {
            return Optional.empty();
        }
        journal.recordCompleted(record(actor, item, TransactionType.ADMIN_PRICE, 0, 0.0));
        audit.log("ADMIN", actorName + " reset market state of " + item.id());
        return Optional.of(after);
    }

    private void recordStock(UUID actor, String actorName, ShopItem item, long delta, String description) {
        int quantity = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, delta));
        journal.recordCompleted(record(actor, item, TransactionType.ADMIN_STOCK, quantity, 0.0));
        audit.log("ADMIN", actorName + " " + description + " stock of " + item.id());
    }

    private TransactionRecord record(UUID actor, ShopItem item, TransactionType type, int quantity, double unitPrice) {
        return new TransactionRecord(UUID.randomUUID(), actor, item.id(), type, TransactionSource.ADMIN, quantity, 0,
                unitPrice, 0.0, item.economy().provider(), item.economy().currency(), System.currentTimeMillis());
    }
}
