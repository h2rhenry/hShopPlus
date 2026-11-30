package corelinks.henry.hshopplus.dynamic;

import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.storage.Database;
import corelinks.henry.hshopplus.storage.PriceHistoryRepository;
import corelinks.henry.hshopplus.storage.SchedulerStateRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DynamicEconomyEngine {

    private static final long TICK_SECONDS = 30L;

    public record UpdateSummary(int processed, int changed) {
    }

    private record Capture(PriceCalculator.Result result, PriceQuote previous, long purchases, long sales, long stock) {
    }

    private final Supplier<ShopCatalog> catalog;
    private final MarketStateStore states;
    private final Supplier<DynamicSettings> settings;
    private final PriceCalculator calculator;
    private final PriceManager prices;
    private final StockService stock;
    private final Database database;
    private final PriceHistoryRepository historyRepository;
    private final SchedulerStateRepository stateRepository;
    private final ScheduledExecutorService executor;
    private final Runnable scheduledUpdateListener;
    private final Logger logger;
    private volatile long lastUpdate = System.currentTimeMillis();
    private volatile ScheduledFuture<?> task;

    public DynamicEconomyEngine(Supplier<ShopCatalog> catalog, MarketStateStore states,
                                Supplier<DynamicSettings> settings, PriceCalculator calculator, PriceManager prices,
                                StockService stock, Database database, PriceHistoryRepository historyRepository,
                                SchedulerStateRepository stateRepository, ScheduledExecutorService executor,
                                Runnable scheduledUpdateListener, Logger logger) {
        this.catalog = catalog;
        this.states = states;
        this.settings = settings;
        this.calculator = calculator;
        this.prices = prices;
        this.stock = stock;
        this.database = database;
        this.historyRepository = historyRepository;
        this.stateRepository = stateRepository;
        this.executor = executor;
        this.scheduledUpdateListener = scheduledUpdateListener;
        this.logger = logger;
    }

    public void initialize(long persistedLastUpdate) {
        executor.execute(() -> {
            try {
                startupRoutine(persistedLastUpdate);
            } catch (RuntimeException exception) {
                logger.log(Level.SEVERE, "Dynamic economy startup routine failed", exception);
            }
            task = executor.scheduleWithFixedDelay(this::tick, TICK_SECONDS, TICK_SECONDS, TimeUnit.SECONDS);
        });
    }

    public void stop() {
        if (task != null) {
            task.cancel(false);
        }
    }

    public long nextUpdateAt() {
        return lastUpdate + settings.get().update().intervalMillis();
    }

    public CompletableFuture<UpdateSummary> runManual() {
        return CompletableFuture.supplyAsync(() -> {
            UpdateSummary summary = runCycle();
            markUpdated(System.currentTimeMillis());
            return summary;
        }, executor);
    }

    private void startupRoutine(long persisted) {
        DynamicSettings current = settings.get();
        long now = System.currentTimeMillis();
        long interval = current.update().intervalMillis();
        if (persisted <= 0) {
            markUpdated(now);
        } else {
            lastUpdate = persisted;
        }
        if (!current.enabled()) {
            return;
        }
        long missed = (now - lastUpdate) / interval;
        if (missed > 0) {
            if (current.update().catchUpAfterRestart()) {
                long cycles = Math.min(missed, current.update().maxCatchUpCycles());
                for (long i = 0; i < cycles; i++) {
                    runCycle();
                }
            }
            markUpdated(lastUpdate + missed * interval);
        }
        if (current.update().updateOnStartup()) {
            runCycle();
            markUpdated(now);
        }
    }

    private void tick() {
        try {
            DynamicSettings current = settings.get();
            long now = System.currentTimeMillis();
            if (!current.enabled() || now < lastUpdate + current.update().intervalMillis()) {
                return;
            }
            runCycle();
            markUpdated(now);
            if (current.update().broadcast()) {
                scheduledUpdateListener.run();
            }
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "Scheduled dynamic economy update failed", exception);
        }
    }

    private void markUpdated(long timestamp) {
        lastUpdate = timestamp;
        database.writeLogged("scheduler state", connection -> {
            stateRepository.put(connection, SchedulerStateRepository.LAST_UPDATE, Long.toString(timestamp));
            return null;
        });
    }

    private synchronized UpdateSummary runCycle() {
        DynamicSettings current = settings.get();
        if (!current.enabled()) {
            return new UpdateSummary(0, 0);
        }
        long now = System.currentTimeMillis();
        List<PriceHistoryEntry> entries = new ArrayList<>();
        int processed = 0;
        int changed = 0;
        for (ShopItem item : catalog.get().items()) {
            if (!item.dynamic() || states.get(item.id()) == null) {
                continue;
            }
            processed++;
            AtomicReference<Capture> capture = new AtomicReference<>();
            MarketState after = states.update(item.id(), state -> {
                long purchases = state.windowPurchased();
                long sales = state.windowSold();
                long level = state.stock();
                boolean tracked = stock.tracked(item);
                if (purchases == 0 && sales == 0 && tracked && current.stabilization().enabled()) {
                    level = recover(level, item.stock().target(), current.stabilization().stockRecoveryRate());
                }
                PriceCalculator.Result result = calculator.calculate(new PriceCalculator.Input(state.multiplier(),
                        state.ema(), level, item.stock().target(), tracked, purchases, sales), current.calculation());
                capture.set(new Capture(result, prices.quote(item, state), purchases, sales, level));
                return state.withStock(level).withCalculation(result.ema(), result.multiplier()).withWindowReset();
            });
            Capture captured = capture.get();
            if (after == null || captured == null) {
                continue;
            }
            PriceQuote updated = prices.quote(item, after);
            boolean priceChanged = Double.compare(updated.buy(), captured.previous().buy()) != 0
                    || Double.compare(updated.sell(), captured.previous().sell()) != 0;
            if (priceChanged) {
                changed++;
            }
            if (priceChanged || captured.purchases() + captured.sales() > 0) {
                entries.add(new PriceHistoryEntry(item.id(), captured.previous().buy(), updated.buy(),
                        captured.previous().sell(), updated.sell(), after.multiplier(), captured.stock(),
                        captured.sales(), captured.purchases(), captured.result().demandIndicator(), now));
            }
        }
        long retentionCutoff = now - TimeUnit.DAYS.toMillis(current.historyRetentionDays());
        database.writeLogged("price history", connection -> {
            if (!entries.isEmpty()) {
                historyRepository.insertAll(connection, entries);
            }
            historyRepository.deleteOlderThan(connection, retentionCutoff);
            return null;
        });
        return new UpdateSummary(processed, changed);
    }

    private static long recover(long stockLevel, long target, double rate) {
        long gap = target - stockLevel;
        if (gap == 0 || rate <= 0.0) {
            return stockLevel;
        }
        long step = Math.min(Math.abs(gap), (long) Math.ceil(Math.abs(gap) * rate));
        return stockLevel + Long.signum(gap) * step;
    }
}
