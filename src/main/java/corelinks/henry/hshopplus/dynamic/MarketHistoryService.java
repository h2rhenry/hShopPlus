package corelinks.henry.hshopplus.dynamic;

import corelinks.henry.hshopplus.storage.Database;
import corelinks.henry.hshopplus.storage.PriceHistoryRepository;
import corelinks.henry.hshopplus.storage.TransactionRepository;
import corelinks.henry.hshopplus.transaction.TransactionRecord;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class MarketHistoryService {

    private final Database database;
    private final PriceHistoryRepository priceHistory;
    private final TransactionRepository transactions;

    public MarketHistoryService(Database database, PriceHistoryRepository priceHistory,
                                TransactionRepository transactions) {
        this.database = database;
        this.priceHistory = priceHistory;
        this.transactions = transactions;
    }

    public CompletableFuture<List<PriceHistoryEntry>> priceHistory(String itemId, int limit) {
        return database.read(connection -> priceHistory.recent(connection, itemId, limit));
    }

    public CompletableFuture<List<TransactionRecord>> transactions(String itemId, int limit) {
        return database.read(connection -> transactions.recent(connection, itemId, limit));
    }
}
