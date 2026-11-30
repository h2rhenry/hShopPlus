package corelinks.henry.hshopplus.sell;

import corelinks.henry.hshopplus.api.ShopTransactionEvent;
import corelinks.henry.hshopplus.config.PluginSettings;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.dynamic.StockService;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.economy.EconomyResult;
import corelinks.henry.hshopplus.item.ItemRegistry;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.transaction.AuditLog;
import corelinks.henry.hshopplus.transaction.TradeResult;
import corelinks.henry.hshopplus.transaction.TradeResult.Outcome;
import corelinks.henry.hshopplus.transaction.TransactionEvents;
import corelinks.henry.hshopplus.transaction.TransactionJournal;
import corelinks.henry.hshopplus.transaction.TransactionLimiter;
import corelinks.henry.hshopplus.transaction.TransactionLocks;
import corelinks.henry.hshopplus.transaction.TransactionRecord;
import corelinks.henry.hshopplus.transaction.TransactionService;
import corelinks.henry.hshopplus.transaction.TransactionSource;
import corelinks.henry.hshopplus.transaction.TransactionType;
import corelinks.henry.hshopplus.util.Numbers;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

public final class SellService {

    private static final int PLAYER_STORAGE_SLOTS = 36;

    private final Supplier<PluginSettings> settings;
    private final ItemRegistry itemRegistry;
    private final Supplier<ShopCatalog> catalog;
    private final PriceManager prices;
    private final StockService stock;
    private final EconomyRegistry economy;
    private final TransactionLocks locks;
    private final TransactionLimiter limiter;
    private final TransactionJournal journal;
    private final AuditLog audit;
    private final Logger logger;

    public SellService(Supplier<PluginSettings> settings, ItemRegistry itemRegistry, Supplier<ShopCatalog> catalog,
                       PriceManager prices, StockService stock, EconomyRegistry economy, TransactionLocks locks,
                       TransactionLimiter limiter, TransactionJournal journal, AuditLog audit, Logger logger) {
        this.settings = settings;
        this.itemRegistry = itemRegistry;
        this.catalog = catalog;
        this.prices = prices;
        this.stock = stock;
        this.economy = economy;
        this.locks = locks;
        this.limiter = limiter;
        this.journal = journal;
        this.audit = audit;
        this.logger = logger;
    }

    public boolean eligible(ItemStack stack) {
        if (!stack.hasItemMeta()) {
            return true;
        }
        ItemMeta meta = stack.getItemMeta();
        if (!settings.get().sell().allowDamaged() && meta instanceof Damageable damageable && damageable.hasDamage()) {
            return false;
        }
        if (meta instanceof BlockStateMeta blockMeta && blockMeta.hasBlockState()
                && blockMeta.getBlockState() instanceof Container container && !container.getInventory().isEmpty()) {
            return false;
        }
        return !(meta instanceof BundleMeta bundle && bundle.hasItems());
    }

    public Optional<ShopItem> identify(ItemStack stack, EconomyKey key) {
        return itemRegistry.identify(stack)
                .flatMap(identity -> catalog.get().byIdentity(identity))
                .filter(item -> item.sellable() && item.economy().equals(key) && eligible(stack));
    }

    public SellSource playerSource(Inventory inventory, ShopItem item, int amount) {
        return new InventorySellSource(inventory, slot -> slot < PLAYER_STORAGE_SLOTS,
                stack -> itemRegistry.identify(stack).filter(item.identity()::equals).isPresent() && eligible(stack), amount);
    }

    public SellSource wholePlayerSource(Inventory inventory) {
        return new InventorySellSource(inventory, slot -> slot < PLAYER_STORAGE_SLOTS, stack -> true, Integer.MAX_VALUE);
    }

    public SellPreview preview(SellSource source, EconomyKey key) {
        Map<String, List<SourceEntry>> grouped = new LinkedHashMap<>();
        Map<String, ShopItem> shopItems = new HashMap<>();
        int unsellable = 0;
        for (SourceEntry entry : source.entries()) {
            Optional<ShopItem> item = identify(entry.stack(), key);
            if (item.isEmpty() || !(prices.quote(item.get()).sell() > 0.0)) {
                unsellable += entry.amount();
                continue;
            }
            shopItems.put(item.get().id(), item.get());
            grouped.computeIfAbsent(item.get().id(), id -> new ArrayList<>()).add(entry);
        }
        int digits = economy.fractionDigits(key);
        List<SellLine> lines = new ArrayList<>();
        Map<String, Double> unitPrices = new HashMap<>();
        Map<String, Integer> amounts = new HashMap<>();
        double total = 0.0;
        for (Map.Entry<String, List<SourceEntry>> group : grouped.entrySet()) {
            ShopItem item = shopItems.get(group.getKey());
            int amount = 0;
            for (SourceEntry entry : group.getValue()) {
                amount += entry.amount();
            }
            PriceQuote quote = prices.quote(item);
            double lineTotal = prices.total(quote.sell(), amount, digits);
            lines.add(new SellLine(item, amount, quote.sell(), lineTotal, group.getValue()));
            unitPrices.put(item.id(), quote.sell());
            amounts.put(item.id(), amount);
            total += lineTotal;
        }
        total = Numbers.round(total, digits);
        return new SellPreview(lines, unsellable, total, new SellSnapshot(unitPrices, amounts, total), key);
    }

    public TradeResult execute(Player player, SellSource source, EconomyKey key, Predicate<SellPreview> expectation) {
        if (!player.hasPermission("hshopplus.sell")) {
            return TradeResult.failure(Outcome.NO_PERMISSION);
        }
        Optional<EconomyProvider> provider = economy.resolve(key);
        if (provider.isEmpty()) {
            return TradeResult.failure(Outcome.PROVIDER_UNAVAILABLE, "provider", key.display());
        }
        UUID playerId = player.getUniqueId();
        if (!locks.tryLock(playerId)) {
            return TradeResult.failure(Outcome.BUSY);
        }
        try {
            return executeSale(player, source, key, expectation, provider.get());
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Unexpected failure during sale by " + player.getName(), exception);
            return TradeResult.failure(Outcome.INTERNAL_ERROR);
        } finally {
            locks.unlock(playerId);
        }
    }

    private TradeResult executeSale(Player player, SellSource source, EconomyKey key,
                                    Predicate<SellPreview> expectation, EconomyProvider provider) {
        UUID playerId = player.getUniqueId();
        if (!limiter.tryAcquire(playerId)) {
            return TradeResult.failure(Outcome.RATE_LIMITED);
        }
        SellPreview preview = preview(source, key);
        if (preview.lines().isEmpty()) {
            return TradeResult.failure(Outcome.NOTHING_TO_SELL);
        }
        if (expectation != null && !expectation.test(preview)) {
            return TradeResult.failure(Outcome.PRICE_CHANGED, "price", economy.format(key, preview.total()));
        }
        int maxQuantity = settings.get().limits().maxQuantityPerTransaction();
        for (SellLine line : preview.lines()) {
            if (line.amount() > maxQuantity) {
                return TradeResult.failure(Outcome.LIMIT_EXCEEDED, "max", String.valueOf(maxQuantity));
            }
        }
        boolean bypass = player.hasPermission(TransactionService.BYPASS_PERMISSION);
        List<SourceEntry> taken = new ArrayList<>();
        Map<SellLine, TransactionRecord> records = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        for (SellLine line : preview.lines()) {
            int impact = bypass ? 0 : limiter.allowedImpact(playerId, line.item().id(), line.amount());
            records.put(line, new TransactionRecord(UUID.randomUUID(), playerId, line.item().id(), TransactionType.SELL,
                    TransactionSource.PLAYER, line.amount(), impact, line.unitPrice(), line.total(), key.provider(),
                    key.currency(), now));
            taken.addAll(line.entries());
        }
        records.values().forEach(journal::begin);
        if (!source.take(taken)) {
            records.values().forEach(record -> journal.rollback(record.id()));
            return TradeResult.failure(Outcome.INTERNAL_ERROR);
        }
        EconomyResult deposit = safeDeposit(provider, playerId, key, preview.total());
        if (!deposit.success()) {
            source.restore(player, taken);
            records.values().forEach(record -> journal.rollback(record.id()));
            return TradeResult.failure(Outcome.ECONOMY_FAILED, "reason", deposit.message());
        }
        try {
            for (Map.Entry<SellLine, TransactionRecord> entry : records.entrySet()) {
                SellLine line = entry.getKey();
                TransactionRecord record = entry.getValue();
                if (!bypass) {
                    stock.applyTrade(line.item(), TransactionType.SELL, line.amount(), record.impactQuantity());
                    limiter.recordImpact(playerId, line.item().id(), record.impactQuantity());
                }
                TransactionEvents.fire(logger, new ShopTransactionEvent(playerId, line.item().id(), TransactionType.SELL,
                        line.amount(), line.unitPrice(), line.total(), key));
            }
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Post-sale bookkeeping failed for " + player.getName(), exception);
        }
        records.values().forEach(record -> journal.commit(record.id()));
        int soldItems = preview.sellableItems();
        if (limiter.isAbnormal(soldItems)) {
            audit.log("ABNORMAL_VOLUME", player.getName() + " sold " + soldItems + " items for " + preview.total());
        }
        return TradeResult.success("trade.sell-success", "amount", String.valueOf(soldItems),
                "price", economy.format(key, preview.total()));
    }

    private EconomyResult safeDeposit(EconomyProvider provider, UUID playerId, EconomyKey key, double total) {
        try {
            return provider.deposit(playerId, key.currency(), total);
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Economy provider " + key.provider() + " threw during deposit", exception);
            return EconomyResult.failure("provider error");
        }
    }
}
