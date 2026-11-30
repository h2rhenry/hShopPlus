package corelinks.henry.hshopplus.api;

import corelinks.henry.hshopplus.dynamic.PriceHistoryEntry;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.item.ItemProvider;
import corelinks.henry.hshopplus.transaction.TransactionRecord;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;

public interface HShopPlusApi {

    Collection<String> itemIds();

    Optional<PriceQuote> quote(String itemId);

    OptionalLong virtualStock(String itemId);

    CompletableFuture<List<PriceHistoryEntry>> priceHistory(String itemId, int limit);

    CompletableFuture<List<TransactionRecord>> recentTransactions(String itemId, int limit);

    void registerEconomyProvider(EconomyProvider provider);

    void registerItemProvider(ItemProvider provider);
}
