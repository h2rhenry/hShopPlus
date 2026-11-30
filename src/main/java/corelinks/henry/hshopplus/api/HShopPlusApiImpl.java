package corelinks.henry.hshopplus.api;

import corelinks.henry.hshopplus.dynamic.MarketHistoryService;
import corelinks.henry.hshopplus.dynamic.PriceHistoryEntry;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.dynamic.StockService;
import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.item.ItemProvider;
import corelinks.henry.hshopplus.item.ItemRegistry;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.transaction.TransactionRecord;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class HShopPlusApiImpl implements HShopPlusApi {

    private final Supplier<ShopCatalog> catalog;
    private final PriceManager prices;
    private final StockService stock;
    private final MarketHistoryService history;
    private final EconomyRegistry economy;
    private final ItemRegistry items;

    public HShopPlusApiImpl(Supplier<ShopCatalog> catalog, PriceManager prices, StockService stock,
                            MarketHistoryService history, EconomyRegistry economy, ItemRegistry items) {
        this.catalog = catalog;
        this.prices = prices;
        this.stock = stock;
        this.history = history;
        this.economy = economy;
        this.items = items;
    }

    @Override
    public Collection<String> itemIds() {
        return catalog.get().items().stream().map(ShopItem::id).toList();
    }

    @Override
    public Optional<PriceQuote> quote(String itemId) {
        return catalog.get().find(itemId).map(prices::quote);
    }

    @Override
    public OptionalLong virtualStock(String itemId) {
        return catalog.get().find(itemId).filter(stock::tracked).map(item -> OptionalLong.of(stock.stock(item)))
                .orElse(OptionalLong.empty());
    }

    @Override
    public CompletableFuture<List<PriceHistoryEntry>> priceHistory(String itemId, int limit) {
        return history.priceHistory(itemId.toLowerCase(), Math.max(1, Math.min(limit, 500)));
    }

    @Override
    public CompletableFuture<List<TransactionRecord>> recentTransactions(String itemId, int limit) {
        return history.transactions(itemId.toLowerCase(), Math.max(1, Math.min(limit, 500)));
    }

    @Override
    public void registerEconomyProvider(EconomyProvider provider) {
        economy.register(provider);
    }

    @Override
    public void registerItemProvider(ItemProvider provider) {
        items.register(provider);
    }
}
