package corelinks.henry.hshopplus.dynamic;

import corelinks.henry.hshopplus.storage.Database;
import corelinks.henry.hshopplus.storage.MarketStatisticsRepository;
import corelinks.henry.hshopplus.storage.StockRepository;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class MarketStatePersister {

    private final MarketStateStore store;
    private final Database database;
    private final StockRepository stockRepository;
    private final MarketStatisticsRepository statisticsRepository;
    private final ScheduledExecutorService scheduler;
    private final Logger logger;
    private ScheduledFuture<?> task;

    public MarketStatePersister(MarketStateStore store, Database database, StockRepository stockRepository,
                                MarketStatisticsRepository statisticsRepository, ScheduledExecutorService scheduler,
                                Logger logger) {
        this.store = store;
        this.database = database;
        this.stockRepository = stockRepository;
        this.statisticsRepository = statisticsRepository;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    public void start(int intervalSeconds) {
        stop();
        task = scheduler.scheduleWithFixedDelay(() -> flush(), intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
    }

    public void stop() {
        if (task != null) {
            task.cancel(false);
            task = null;
        }
    }

    public CompletableFuture<Void> flush() {
        List<MarketState> batch = store.drainDirty();
        if (batch.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return database.write(connection -> {
            stockRepository.upsertAll(connection, batch);
            statisticsRepository.upsertAll(connection, batch);
            return (Void) null;
        }).exceptionally(failure -> {
            store.markDirty(batch);
            logger.log(Level.SEVERE, "Failed to persist market state; will retry", failure.getCause() == null ? failure : failure.getCause());
            return null;
        });
    }
}
