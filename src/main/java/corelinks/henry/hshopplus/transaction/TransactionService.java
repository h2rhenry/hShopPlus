package corelinks.henry.hshopplus.transaction;

import corelinks.henry.hshopplus.api.ShopTransactionEvent;
import corelinks.henry.hshopplus.config.PluginSettings.LimitSettings;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.dynamic.StockService;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.economy.EconomyResult;
import corelinks.henry.hshopplus.item.ItemService;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.transaction.TradeResult.Outcome;
import corelinks.henry.hshopplus.util.Inventories;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class TransactionService {

    public static final String BYPASS_PERMISSION = "hshopplus.bypass.dynamic";

    private final Supplier<LimitSettings> limits;
    private final EconomyRegistry economy;
    private final PriceManager prices;
    private final StockService stock;
    private final ItemService items;
    private final TransactionLocks locks;
    private final TransactionLimiter limiter;
    private final TransactionJournal journal;
    private final AuditLog audit;
    private final Logger logger;

    public TransactionService(Supplier<LimitSettings> limits, EconomyRegistry economy, PriceManager prices,
                              StockService stock, ItemService items, TransactionLocks locks,
                              TransactionLimiter limiter, TransactionJournal journal, AuditLog audit, Logger logger) {
        this.limits = limits;
        this.economy = economy;
        this.prices = prices;
        this.stock = stock;
        this.items = items;
        this.locks = locks;
        this.limiter = limiter;
        this.journal = journal;
        this.audit = audit;
        this.logger = logger;
    }

    public TradeResult buy(Player player, ShopItem item, int quantity, double expectedUnitPrice) {
        if (!player.hasPermission("hshopplus.use")) {
            return TradeResult.failure(Outcome.NO_PERMISSION);
        }
        int maxQuantity = limits.get().maxQuantityPerTransaction();
        if (quantity <= 0 || quantity > maxQuantity) {
            return TradeResult.failure(Outcome.INVALID_QUANTITY, "max", String.valueOf(maxQuantity));
        }
        if (!item.buyable()) {
            return TradeResult.failure(Outcome.NOT_BUYABLE, "item", item.displayName());
        }
        Optional<EconomyProvider> provider = economy.resolve(item.economy());
        if (provider.isEmpty()) {
            return TradeResult.failure(Outcome.PROVIDER_UNAVAILABLE, "provider", item.economy().display());
        }
        UUID playerId = player.getUniqueId();
        if (!locks.tryLock(playerId)) {
            return TradeResult.failure(Outcome.BUSY);
        }
        try {
            return executeBuy(player, item, quantity, expectedUnitPrice, provider.get());
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Unexpected failure during purchase by " + player.getName(), exception);
            return TradeResult.failure(Outcome.INTERNAL_ERROR);
        } finally {
            locks.unlock(playerId);
        }
    }

    private TradeResult executeBuy(Player player, ShopItem item, int quantity, double expectedUnitPrice,
                                   EconomyProvider provider) {
        UUID playerId = player.getUniqueId();
        EconomyKey key = item.economy();
        if (!limiter.tryAcquire(playerId)) {
            return TradeResult.failure(Outcome.RATE_LIMITED);
        }
        PriceQuote quote = prices.quote(item);
        double unit = quote.buy();
        if (!(unit > 0.0) || !Double.isFinite(unit)) {
            return TradeResult.failure(Outcome.ITEM_UNAVAILABLE, "item", item.displayName());
        }
        if (!Double.isNaN(expectedUnitPrice) && Double.compare(expectedUnitPrice, unit) != 0) {
            return TradeResult.failure(Outcome.PRICE_CHANGED, "price", economy.format(key, unit));
        }
        double total = prices.total(unit, quantity, economy.fractionDigits(key));
        if (!stock.canPurchase(item, quantity)) {
            return TradeResult.failure(Outcome.INSUFFICIENT_STOCK, "item", item.displayName(),
                    "stock", String.valueOf(stock.stock(item)));
        }
        List<ItemStack> stacks = items.createStacks(item, quantity);
        if (stacks.isEmpty()) {
            return TradeResult.failure(Outcome.ITEM_UNAVAILABLE, "item", item.displayName());
        }
        if (!Inventories.canFit(player.getInventory(), stacks)) {
            return TradeResult.failure(Outcome.NO_SPACE);
        }
        if (provider.balance(playerId, key.currency()) + 1.0E-9 < total) {
            return TradeResult.failure(Outcome.INSUFFICIENT_FUNDS, "price", economy.format(key, total));
        }
        boolean bypass = player.hasPermission(BYPASS_PERMISSION);
        int impact = bypass ? 0 : limiter.allowedImpact(playerId, item.id(), quantity);
        if (limiter.isAbnormal(quantity)) {
            audit.log("ABNORMAL_VOLUME", player.getName() + " bought " + quantity + "x " + item.id());
        }
        TransactionRecord record = new TransactionRecord(UUID.randomUUID(), playerId, item.id(), TransactionType.BUY,
                TransactionSource.PLAYER, quantity, impact, unit, total, key.provider(), key.currency(),
                System.currentTimeMillis());
        journal.begin(record);
        EconomyResult withdrawal = safeWithdraw(provider, playerId, key, total);
        if (!withdrawal.success()) {
            journal.rollback(record.id());
            return TradeResult.failure(Outcome.ECONOMY_FAILED, "reason", withdrawal.message());
        }
        int delivered = 0;
        try {
            for (ItemStack stack : stacks) {
                Inventories.giveOrDrop(player, stack);
                delivered++;
            }
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Delivery failed for transaction " + record.id(), exception);
            if (delivered == 0) {
                provider.deposit(playerId, key.currency(), total);
                journal.rollback(record.id());
                return TradeResult.failure(Outcome.INTERNAL_ERROR);
            }
        }
        if (!bypass) {
            stock.applyTrade(item, TransactionType.BUY, quantity, impact);
            limiter.recordImpact(playerId, item.id(), impact);
        }
        journal.commit(record.id());
        TransactionEvents.fire(logger, new ShopTransactionEvent(playerId, item.id(), TransactionType.BUY, quantity, unit, total, key));
        return TradeResult.success("trade.buy-success", "item", item.displayName(), "amount", String.valueOf(quantity),
                "price", economy.format(key, total));
    }

    private EconomyResult safeWithdraw(EconomyProvider provider, UUID playerId, EconomyKey key, double total) {
        try {
            return provider.withdraw(playerId, key.currency(), total);
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Economy provider " + key.provider() + " threw during withdrawal", exception);
            return EconomyResult.failure("provider error");
        }
    }
}
